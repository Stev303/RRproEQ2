# Rr Pro EQ — ProGuard / R8 rules
-keep class com.rrpro.eq.domain.model.** { *; }
-keepclassmembers class * {
    @kotlinx.serialization.Serializable <methods>;
}
# JNI bridge: keep the class and native method signatures referenced from C++
-keep class com.rrpro.eq.audio.NativeDspBridge { *; }
