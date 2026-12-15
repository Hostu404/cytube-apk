# R8 runs on release builds (see app/build.gradle.kts). These rules are
# deliberately conservative — the unit tests run against unshrunk code, so
# nothing would catch a method R8 stripped that only mattered at runtime;
# every dependency that leans on reflection is kept whole rather than trimmed.

# ---- CyTube protocol / Socket.IO ----
-keep class io.socket.** { *; }
-dontwarn io.socket.**

# ---- OkHttp / okio ----
# Both ship their own consumer rules inside their jars, which AGP merges in
# automatically — these are kept explicit anyway, as a safety net.
-dontwarn okhttp3.**
-dontwarn okio.**
-keep class okhttp3.** { *; }
-keep interface okhttp3.** { *; }

# ---- Jsoup (chat/MOTD/poll HTML handling) ----
-dontwarn org.jsoup.**

# ---- Kotlin / coroutines metadata ----
-keepattributes Signature, InnerClasses, EnclosingMethod, *Annotation*, Exceptions
-keepclassmembers class kotlin.Metadata { *; }
-dontwarn kotlin.**
-dontwarn kotlinx.coroutines.**

# ---- Logging ----
# Release builds keep warnings and errors, for bug reports, but not the
# chatter: debug, verbose and info calls are taken out, with the strings built
# for them.
-assumenosideeffects class android.util.Log {
    public static int v(...);
    public static int d(...);
    public static int i(...);
}
