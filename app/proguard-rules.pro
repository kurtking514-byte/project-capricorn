# Project Capricorn
# 6.1: Vosk talks to its native library through JNA, which finds classes by name.
-keep class com.sun.jna.** { *; }
-keep class * implements com.sun.jna.** { *; }
-keep class org.vosk.** { *; }
-dontwarn java.awt.**
# 7.1: MediaPipe LLM Inference (its native code calls back into these classes by name)
-keep class com.google.mediapipe.** { *; }
-dontwarn com.google.mediapipe.**
-keep class * extends com.google.protobuf.GeneratedMessageLite { *; }
-dontwarn com.google.protobuf.**
-dontwarn com.google.auto.value.**
-dontwarn com.google.errorprone.annotations.**
-dontwarn javax.lang.model.**
