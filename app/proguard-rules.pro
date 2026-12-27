# Keep line number information for readable crash stack traces in release builds.
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Preserve Kotlin metadata and runtime generic signatures used by coroutines & Firebase AI Logic.
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod

# Keep BuildConfig and App Check provider factories instantiated reflectively by Firebase.
-keep class com.example.BuildConfig { *; }
-keep class com.google.firebase.appcheck.** { *; }
-dontwarn com.google.android.recaptcha.**

# Keep Jimi's BroadcastReceivers referenced by AndroidManifest.xml.
-keep public class com.example.util.StudyReminderReceiver
-keep public class com.example.util.StudyReminderBootReceiver

# Firebase AI Logic / Kotlinx Serialization internal types.
-keepattributes RuntimeVisibleAnnotations,RuntimeVisibleParameterAnnotations
-dontwarn kotlinx.serialization.**
