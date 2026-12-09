# Keep AppScaler reflection bridges, receivers, and data classes intact under R8
-keep class io.github.gamehacra.appscaler.compat.** { *; }
-keep class io.github.gamehacra.appscaler.receiver.BootCompletedReceiver { *; }
-keep class io.github.gamehacra.appscaler.data.** { *; }
-keep class io.github.gamehacra.appscaler.domain.** { *; }

# Keep Android hidden/system framework classes accessed reflectively
-dontwarn android.app.compat.**
-dontwarn com.android.internal.compat.**
-dontwarn android.app.GameManager
-dontwarn android.app.GameModeConfiguration
-dontwarn android.app.GameModeConfiguration$Builder
-dontwarn android.app.IActivityManager
-dontwarn android.app.ActivityManagerNative
-dontwarn android.os.ServiceManager
