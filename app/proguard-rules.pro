# Swaraj Library Release R8 / ProGuard Configuration
# Harden APK bytecode against reverse engineering while preserving Firebase & Play Integrity reflection.

-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile
-keepattributes Signature,*Annotation*,EnclosingMethod,InnerClasses

# Keep data models and WorkManager workers/Room databases used via reflection under R8 full mode
-keep class com.example.swarajlibrary.data.** { *; }
-keep class com.example.swarajlibrary.notifications.MembershipReminderWorker { *; }
-keepclassmembers class * {
    @com.google.firebase.firestore.PropertyName *;
}
-keep class * extends androidx.room.RoomDatabase { *; }
-keep class androidx.work.impl.WorkDatabase_Impl { *; }
-keep class * extends androidx.work.ListenableWorker { *; }
-keep class * implements androidx.startup.Initializer { *; }

# Firebase, Firestore, Auth & Play Integrity App Check
-keep class com.google.firebase.** { *; }
-keep class com.google.android.gms.** { *; }
-keep class com.google.android.play.core.integrity.** { *; }
-dontwarn com.google.firebase.**
-dontwarn com.google.android.gms.**
-dontwarn org.bouncycastle.**

# Strip debug logs in release builds
-assumenosideeffects class android.util.Log {
    public static int v(...);
    public static int d(...);
    public static int i(...);
}
