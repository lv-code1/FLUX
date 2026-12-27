-dontobfuscate
-dontoptimize
-keepclasseswithmembers class * {
    native <methods>;
}
-dontwarn androidx.window.extensions.**
-dontwarn androidx.window.sidecar.**

# LiteRT-LM uses JNI-backed classes discovered at runtime.
-keep class com.google.ai.edge.litertlm.** { *; }
