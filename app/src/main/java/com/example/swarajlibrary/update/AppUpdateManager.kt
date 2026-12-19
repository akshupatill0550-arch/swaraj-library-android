package com.example.swarajlibrary.update

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.example.swarajlibrary.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL
import java.security.MessageDigest

/**
 * Metadata parsed from the hosted update manifest (`https://swaraj-library-akshu.web.app/version.json`).
 */
data class AppUpdateManifest(
    val latestVersionCode: Int,
    val latestVersionName: String,
    val apkUrl: String,
    val portalUrl: String,
    val apkSizeBytes: Long,
    val apkSha256: String,
    val releaseNotes: String,
    val minRequiredVersionCode: Int = 1
) {
    fun isUpdateAvailable(currentVersionCode: Int): Boolean = latestVersionCode > currentVersionCode

    fun isMandatory(currentVersionCode: Int): Boolean =
        latestVersionCode > currentVersionCode && currentVersionCode < minRequiredVersionCode
}

sealed class UpdateCheckOutcome {
    data class Available(val manifest: AppUpdateManifest) : UpdateCheckOutcome()
    data class UpToDate(val currentVersionName: String, val manifest: AppUpdateManifest) : UpdateCheckOutcome()
    data class Error(val message: String) : UpdateCheckOutcome()
}

sealed class ApkDownloadOutcome {
    data class Ready(val apkFile: File, val verifiedSha256: String) : ApkDownloadOutcome()
    data class Error(val message: String) : ApkDownloadOutcome()
}

sealed class InstallLaunchResult {
    object Launched : InstallLaunchResult()
    object NeedsUnknownSourcePermission : InstallLaunchResult()
    data class Error(val message: String) : InstallLaunchResult()
}

/**
 * Handles remote version checks, verified HTTPS APK downloads, SHA-256 + signing-certificate
 * integrity validation, and launching Android's system PackageInstaller via [FileProvider].
 */
object AppUpdateManager {

    const val MANIFEST_URL = "https://swaraj-library-akshu.web.app/version.json"
    const val PORTAL_FALLBACK_URL = "https://swaraj-library-akshu.web.app"

    // SHA-256 digest of the Swaraj Library release keystore certificate (`keystore/swaraj-release.jks`)
    const val EXPECTED_SIGNER_CERT_SHA256 =
        "15ae9734649f76da6012552bde06c1b1c60448d8ef47f09e4fe73f9ba5df9c92"

    private val ALLOWED_EXACT_HOSTS = setOf(
        "swaraj-library-akshu.web.app",
        "swaraj-library-akshu.firebaseapp.com",
        "drive.usercontent.google.com",
        "drive.google.com",
        "github.com",
        "objects.githubusercontent.com",
        "release-assets.githubusercontent.com"
    )

    private const val CONNECT_TIMEOUT_MS = 15_000
    private const val READ_TIMEOUT_MS = 30_000
    private const val MAX_REDIRECTS = 6
    private const val MAX_MANIFEST_BYTES = 64 * 1024
    private const val MAX_APK_BYTES = 120L * 1024L * 1024L

    fun isTrustedHttpsUrl(rawUrl: String): Boolean {
        val trimmed = rawUrl.trim()
        if (trimmed.isEmpty()) return false
        val uri = try {
            URI(trimmed)
        } catch (_: Exception) {
            return false
        }
        if (!uri.scheme.equals("https", ignoreCase = true)) return false
        val host = uri.host?.lowercase()?.trimEnd('.') ?: return false
        if (host in ALLOWED_EXACT_HOSTS) return true
        return host.endsWith(".googleusercontent.com") || host.endsWith(".githubusercontent.com")
    }

    internal fun evaluateUpdate(
        manifest: AppUpdateManifest,
        currentVersionCode: Int,
        currentVersionName: String
    ): UpdateCheckOutcome {
        if (!isTrustedHttpsUrl(manifest.apkUrl)) {
            return UpdateCheckOutcome.Error("Blocked untrusted update download host.")
        }
        return if (manifest.isUpdateAvailable(currentVersionCode)) {
            UpdateCheckOutcome.Available(manifest)
        } else {
            UpdateCheckOutcome.UpToDate(currentVersionName, manifest)
        }
    }

    /**
     * Parses a flat JSON manifest object into [AppUpdateManifest] without Android-only JSON classes
     * so pure JVM unit tests run identically.
     */
    fun parseManifestJson(json: String): AppUpdateManifest? {
        val fields = parseFlatJsonObject(json) ?: return null
        val versionCode = fields["latestVersionCode"]?.toIntOrNull() ?: return null
        val versionName = fields["latestVersionName"]?.trim().orEmpty()
        val apkUrl = fields["apkUrl"]?.trim().orEmpty()
        if (versionCode <= 0 || versionName.isEmpty() || !isTrustedHttpsUrl(apkUrl)) return null

        val portalRaw = fields["portalUrl"]?.trim().orEmpty()
        val portalUrl = if (isTrustedHttpsUrl(portalRaw)) portalRaw else PORTAL_FALLBACK_URL
        val apkSizeBytes = fields["apkSizeBytes"]?.toLongOrNull()?.coerceAtLeast(0L) ?: 0L
        val apkSha256 = fields["apkSha256"]?.trim()?.lowercase().orEmpty()
        if (apkSha256.isNotEmpty() && !apkSha256.matches(Regex("^[0-9a-f]{64}$"))) return null
        val releaseNotes = fields["releaseNotes"]?.trim().orEmpty()
        val minRequired = fields["minRequiredVersionCode"]?.toIntOrNull()?.coerceAtLeast(1) ?: 1

        return AppUpdateManifest(
            latestVersionCode = versionCode,
            latestVersionName = versionName,
            apkUrl = apkUrl,
            portalUrl = portalUrl,
            apkSizeBytes = apkSizeBytes,
            apkSha256 = apkSha256,
            releaseNotes = releaseNotes,
            minRequiredVersionCode = minRequired
        )
    }

    suspend fun checkForUpdates(
        currentVersionCode: Int = BuildConfig.VERSION_CODE,
        currentVersionName: String = BuildConfig.VERSION_NAME
    ): UpdateCheckOutcome = withContext(Dispatchers.IO) {
        try {
            val cacheBustedUrl = "$MANIFEST_URL?t=${System.currentTimeMillis()}"
            val conn = openTrustedConnection(cacheBustedUrl, accept = "application/json")
            try {
                val status = conn.responseCode
                if (status != HttpURLConnection.HTTP_OK) {
                    return@withContext UpdateCheckOutcome.Error("Update server returned HTTP $status")
                }
                val body = conn.inputStream.use { stream ->
                    val bytes = stream.readNBytesCompat(MAX_MANIFEST_BYTES)
                    bytes.toString(Charsets.UTF_8)
                }
                val manifest = parseManifestJson(body)
                    ?: return@withContext UpdateCheckOutcome.Error("Invalid update manifest received.")
                evaluateUpdate(manifest, currentVersionCode, currentVersionName)
            } finally {
                conn.disconnect()
            }
        } catch (e: Exception) {
            UpdateCheckOutcome.Error(e.localizedMessage ?: "Unable to check for updates.")
        }
    }

    suspend fun downloadAndVerifyApk(
        context: Context,
        manifest: AppUpdateManifest,
        onProgress: (downloadedBytes: Long, totalBytes: Long) -> Unit
    ): ApkDownloadOutcome = withContext(Dispatchers.IO) {
        if (!isTrustedHttpsUrl(manifest.apkUrl)) {
            return@withContext ApkDownloadOutcome.Error("Untrusted download URL blocked.")
        }
        val updatesDir = File(context.cacheDir, "updates").apply { mkdirs() }
        val safeVersion = manifest.latestVersionName.replace(Regex("[^a-zA-Z0-9._-]"), "_")
        val targetFile = File(updatesDir, "SwarajLibrary-v$safeVersion.apk")
        val tempFile = File(updatesDir, "SwarajLibrary-v$safeVersion.apk.tmp")

        // Clean older APKs from cache before downloading
        updatesDir.listFiles()?.forEach { existing ->
            if (existing.absolutePath != tempFile.absolutePath) {
                existing.delete()
            }
        }
        if (tempFile.exists()) tempFile.delete()

        try {
            val conn = openTrustedConnection(manifest.apkUrl, accept = "application/vnd.android.package-archive,*/*")
            try {
                val status = conn.responseCode
                if (status != HttpURLConnection.HTTP_OK) {
                    return@withContext ApkDownloadOutcome.Error("Download failed (HTTP $status)")
                }
                val contentType = conn.contentType?.lowercase().orEmpty()
                if (contentType.startsWith("text/html")) {
                    return@withContext ApkDownloadOutcome.Error("Download link returned web page instead of APK.")
                }

                val reportedLength = conn.contentLengthLongCompat()
                val expectedTotal = when {
                    reportedLength > 0L -> reportedLength
                    manifest.apkSizeBytes > 0L -> manifest.apkSizeBytes
                    else -> -1L
                }
                if (expectedTotal > MAX_APK_BYTES) {
                    return@withContext ApkDownloadOutcome.Error("APK exceeds safe size limit.")
                }

                val digest = MessageDigest.getInstance("SHA-256")
                var totalRead = 0L
                var lastReportedRead = 0L
                val buffer = ByteArray(16 * 1024)
                var headerChecked = false

                conn.inputStream.use { input ->
                    FileOutputStream(tempFile).use { output ->
                        while (true) {
                            val read = input.read(buffer)
                            if (read <= 0) break
                            if (!headerChecked && read >= 2) {
                                // Android APKs are ZIP containers starting with "PK" (0x50, 0x4B)
                                if (buffer[0] != 0x50.toByte() || buffer[1] != 0x4B.toByte()) {
                                    return@withContext ApkDownloadOutcome.Error("Downloaded file is not a valid APK package.")
                                }
                                headerChecked = true
                            }
                            totalRead += read
                            if (totalRead > MAX_APK_BYTES) {
                                return@withContext ApkDownloadOutcome.Error("Downloaded file exceeded max size.")
                            }
                            digest.update(buffer, 0, read)
                            output.write(buffer, 0, read)
                            if (totalRead - lastReportedRead >= 65_536L || (expectedTotal > 0L && totalRead >= expectedTotal)) {
                                lastReportedRead = totalRead
                                onProgress(totalRead, expectedTotal)
                            }
                        }
                        output.fd.sync()
                    }
                }
                onProgress(totalRead, expectedTotal)

                if (totalRead < 1024L || !headerChecked) {
                    tempFile.delete()
                    return@withContext ApkDownloadOutcome.Error("Downloaded APK was incomplete.")
                }

                val actualSha256 = digest.digest().joinToString("") { "%02x".format(it) }
                if (manifest.apkSha256.isNotEmpty() && !actualSha256.equals(manifest.apkSha256, ignoreCase = true)) {
                    tempFile.delete()
                    return@withContext ApkDownloadOutcome.Error("Security checksum mismatch. Download aborted.")
                }

                val certCheck = verifyApkCertificateAndPackage(context, tempFile)
                if (certCheck != null) {
                    tempFile.delete()
                    return@withContext ApkDownloadOutcome.Error(certCheck)
                }

                if (targetFile.exists()) targetFile.delete()
                if (!tempFile.renameTo(targetFile)) {
                    tempFile.copyTo(targetFile, overwrite = true)
                    tempFile.delete()
                }
                ApkDownloadOutcome.Ready(targetFile, actualSha256)
            } finally {
                conn.disconnect()
            }
        } catch (e: Exception) {
            tempFile.delete()
            ApkDownloadOutcome.Error(e.localizedMessage ?: "Download failed.")
        }
    }

    fun verifyApkCertificateAndPackage(context: Context, apkFile: File): String? {
        return try {
            val pm = context.packageManager
            val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                PackageManager.GET_SIGNING_CERTIFICATES
            } else {
                @Suppress("DEPRECATION")
                PackageManager.GET_SIGNATURES
            }
            val pkgInfo = pm.getPackageArchiveInfo(apkFile.absolutePath, flags)
                ?: return "Unable to inspect downloaded APK."
            if (pkgInfo.packageName != context.packageName) {
                return "Package ID mismatch (${pkgInfo.packageName})."
            }

            val signerBytesList: List<ByteArray> = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val signingInfo = pkgInfo.signingInfo ?: return "Downloaded APK has no signing info."
                val signers = if (signingInfo.hasMultipleSigners()) {
                    signingInfo.apkContentsSigners
                } else {
                    signingInfo.signingCertificateHistory
                }
                signers?.map { it.toByteArray() } ?: emptyList()
            } else {
                @Suppress("DEPRECATION")
                pkgInfo.signatures?.map { it.toByteArray() } ?: emptyList()
            }

            if (signerBytesList.isEmpty()) return "Downloaded APK signature missing."

            val md = MessageDigest.getInstance("SHA-256")
            val certSha256s = signerBytesList.map { certBytes ->
                md.reset()
                md.digest(certBytes).joinToString("") { "%02x".format(it) }
            }

            val installedCertSha256s = getInstalledSignerSha256s(context)
            val trustedSet = (installedCertSha256s + EXPECTED_SIGNER_CERT_SHA256).toSet()
            if (certSha256s.none { it in trustedSet }) {
                return "APK signing certificate is not trusted for Swaraj Library."
            }
            null
        } catch (e: Exception) {
            e.localizedMessage ?: "Failed to verify APK certificate."
        }
    }

    private fun getInstalledSignerSha256s(context: Context): List<String> {
        return try {
            val pm = context.packageManager
            val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                PackageManager.GET_SIGNING_CERTIFICATES
            } else {
                @Suppress("DEPRECATION")
                PackageManager.GET_SIGNATURES
            }
            val pkgInfo = pm.getPackageInfo(context.packageName, flags)
            val rawSigners = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val info = pkgInfo.signingInfo ?: return emptyList()
                (if (info.hasMultipleSigners()) info.apkContentsSigners else info.signingCertificateHistory)
                    ?.map { it.toByteArray() } ?: emptyList()
            } else {
                @Suppress("DEPRECATION")
                pkgInfo.signatures?.map { it.toByteArray() } ?: emptyList()
            }
            val md = MessageDigest.getInstance("SHA-256")
            rawSigners.map { bytes ->
                md.reset()
                md.digest(bytes).joinToString("") { "%02x".format(it) }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun canRequestPackageInstalls(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.packageManager.canRequestPackageInstalls()
        } else {
            true
        }
    }

    fun createUnknownSourcesSettingsIntent(context: Context): Intent {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}")
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        } else {
            Intent(Settings.ACTION_SECURITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    fun launchPackageInstaller(context: Context, apkFile: File): InstallLaunchResult {
        if (!canRequestPackageInstalls(context)) {
            return InstallLaunchResult.NeedsUnknownSourcePermission
        }
        return try {
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                apkFile
            )
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(intent)
            InstallLaunchResult.Launched
        } catch (e: Exception) {
            InstallLaunchResult.Error(e.localizedMessage ?: "Unable to launch package installer.")
        }
    }

    fun openUrlInBrowser(context: Context, rawUrl: String): Boolean {
        if (!isTrustedHttpsUrl(rawUrl)) return false
        return try {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(rawUrl.trim())).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        } catch (_: Exception) {
            false
        }
    }

    fun computeSha256Hex(file: File): String {
        val md = MessageDigest.getInstance("SHA-256")
        val buf = ByteArray(16 * 1024)
        FileInputStream(file).use { fis ->
            while (true) {
                val n = fis.read(buf)
                if (n <= 0) break
                md.update(buf, 0, n)
            }
        }
        return md.digest().joinToString("") { "%02x".format(it) }
    }

    private fun openTrustedConnection(startUrl: String, accept: String): HttpURLConnection {
        var currentUrl = startUrl
        repeat(MAX_REDIRECTS) {
            require(isTrustedHttpsUrl(currentUrl)) { "Untrusted HTTPS URL: $currentUrl" }
            val conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = false
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                requestMethod = "GET"
                setRequestProperty("Accept", accept)
                setRequestProperty("Cache-Control", "no-cache")
                setRequestProperty("User-Agent", "SwarajLibrary/${BuildConfig.VERSION_NAME} (Android)")
            }
            val code = conn.responseCode
            if (code in listOf(
                    HttpURLConnection.HTTP_MOVED_PERM,
                    HttpURLConnection.HTTP_MOVED_TEMP,
                    HttpURLConnection.HTTP_SEE_OTHER,
                    307,
                    308
                )
            ) {
                val location = conn.getHeaderField("Location")
                conn.disconnect()
                require(!location.isNullOrBlank()) { "Empty redirect target" }
                currentUrl = URL(URL(currentUrl), location).toString()
            } else {
                return conn
            }
        }
        throw IllegalStateException("Too many redirects while fetching $startUrl")
    }

    private fun HttpURLConnection.contentLengthLongCompat(): Long {
        val raw = getHeaderField("Content-Length")?.trim()
        return raw?.toLongOrNull() ?: -1L
    }

    private fun java.io.InputStream.readNBytesCompat(limit: Int): ByteArray {
        val out = java.io.ByteArrayOutputStream()
        val buf = ByteArray(4096)
        var total = 0
        while (total < limit) {
            val read = read(buf, 0, minOf(buf.size, limit - total))
            if (read <= 0) break
            out.write(buf, 0, read)
            total += read
        }
        return out.toByteArray()
    }

    internal fun parseFlatJsonObject(json: String): Map<String, String>? {
        val s = json.trim()
        if (!s.startsWith("{") || !s.endsWith("}")) return null
        val map = linkedMapOf<String, String>()
        var i = 1
        val len = s.length - 1

        fun skipWs() {
            while (i < len && s[i].isWhitespace()) i++
        }

        fun readJsonString(): String? {
            if (i >= len || s[i] != '"') return null
            i++
            val sb = StringBuilder()
            while (i < len) {
                val c = s[i++]
                when (c) {
                    '"' -> return sb.toString()
                    '\\' -> {
                        if (i >= len) return null
                        when (val esc = s[i++]) {
                            '"', '\\', '/' -> sb.append(esc)
                            'b' -> sb.append('\b')
                            'f' -> sb.append('\u000C')
                            'n' -> sb.append('\n')
                            'r' -> sb.append('\r')
                            't' -> sb.append('\t')
                            'u' -> {
                                if (i + 4 > len) return null
                                val code = s.substring(i, i + 4).toIntOrNull(16) ?: return null
                                sb.append(code.toChar())
                                i += 4
                            }
                            else -> sb.append(esc)
                        }
                    }
                    else -> sb.append(c)
                }
            }
            return null
        }

        fun readScalarToken(): String {
            val start = i
            while (i < len && s[i] != ',' && !s[i].isWhitespace()) i++
            return s.substring(start, i)
        }

        while (i < len) {
            skipWs()
            if (i >= len) break
            if (s[i] == ',') {
                i++
                continue
            }
            val key = readJsonString() ?: return null
            skipWs()
            if (i >= len || s[i] != ':') return null
            i++
            skipWs()
            if (i >= len) return null
            val value = if (s[i] == '"') {
                readJsonString() ?: return null
            } else {
                readScalarToken()
            }
            map[key] = value
            skipWs()
            if (i < len && s[i] == ',') i++
        }
        return map
    }
}
