# Keep enum values used by JSON serialization via valueOf/name
-keepclassmembers enum com.sensupie.app.data.** {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}

# Keep Android service/receiver/activity entry points
-keep class com.sensupie.app.overlay.PieAccessibilityService { *; }
-keep class com.sensupie.app.tile.PieTileService { *; }
-keep class com.sensupie.app.controls.NotificationClearer { *; }
-keep class com.sensupie.app.reliability.** { *; }
