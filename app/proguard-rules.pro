# KidsMod R8 / ProGuard Rules
# Keep Android components declared in AndroidManifest.xml (automatically kept by aapt2,
# listed explicitly here for clarity and safety).
-keep class com.kidsmod.tv.gate.ParentalGateActivity
-keep class com.kidsmod.tv.setup.SetupActivity
-keep class com.kidsmod.tv.launcher.KidLauncherActivity
-keep class com.kidsmod.tv.service.KioskAccessibilityService
-keep class com.kidsmod.tv.service.KioskWatchdogService
-keep class com.kidsmod.tv.receiver.BootReceiver

# Strip debug/verbose Log calls in release builds
-assumenosideeffects class android.util.Log {
    public static int v(...);
    public static int d(...);
}
