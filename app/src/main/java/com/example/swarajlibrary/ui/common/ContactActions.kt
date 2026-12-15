package com.example.swarajlibrary.ui.common

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast

object ContactActions {

    fun dialPhone(context: Context, phone: String) {
        val clean = phone.trim()
        if (clean.isBlank()) {
            Toast.makeText(context, "Phone number not saved", Toast.LENGTH_SHORT).show()
            return
        }
        try {
            val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$clean"))
            context.startActivity(intent)
        } catch (e: Exception) {
            Toast.makeText(context, "Unable to open phone dialer", Toast.LENGTH_SHORT).show()
        }
    }

    fun normalizeWhatsAppDigits(phone: String): String {
        val trimmedDigits = phone.filter { it.isDigit() }.trimStart('0')
        if (trimmedDigits.length < 10) return ""
        return if (trimmedDigits.length == 10) "91$trimmedDigits" else trimmedDigits
    }

    fun openWhatsApp(context: Context, phone: String, message: String = "") {
        val formatted = normalizeWhatsAppDigits(phone)
        if (formatted.isEmpty()) {
            Toast.makeText(context, "Valid 10-digit phone number required", Toast.LENGTH_SHORT).show()
            return
        }
        val encoded = Uri.encode(message)
        val url = if (message.isBlank()) {
            "https://wa.me/$formatted"
        } else {
            "https://wa.me/$formatted?text=$encoded"
        }
        try {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        } catch (e: Exception) {
            Toast.makeText(context, "Unable to open WhatsApp", Toast.LENGTH_SHORT).show()
        }
    }

    fun shareText(context: Context, title: String, text: String) {
        try {
            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_SUBJECT, title)
                putExtra(Intent.EXTRA_TEXT, text)
            }
            context.startActivity(Intent.createChooser(sendIntent, title))
        } catch (e: Exception) {
            Toast.makeText(context, "Unable to open share menu", Toast.LENGTH_SHORT).show()
        }
    }
}
