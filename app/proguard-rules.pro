# Minimal R8 / ProGuard rules for Ayah on Unlock (release build).
# Media3 1.4.1 and AndroidX libraries bundle their own consumer keep rules.
# BackupManager uses a pure Kotlin JSON codec (no reflection / Gson required).

# Preserve stack trace line numbers and source file names for crash diagnostics.
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Android framework entry points declared in AndroidManifest.xml (belt-and-suspenders
# alongside AAPT-generated rules).
-keep public class com.example.verses.MainActivity {
    public <init>();
}
-keep public class com.example.verses.VerseWallpaperService {
    public <init>();
}
-keep public class com.example.verses.AudioPlaybackService {
    public <init>();
}
-keep public class com.example.verses.VerseWidgetProvider {
    public <init>();
}
-keep public class com.example.verses.PrayerWidgetProvider {
    public <init>();
}
-keep public class com.example.verses.PrayerReminderReceiver {
    public <init>();
}
-keep public class com.example.verses.PrayerDndReceiver {
    public <init>();
}
-keep public class com.example.verses.PrayerScheduleChangeReceiver {
    public <init>();
}
-keep public class com.example.verses.VerseCardProvider {
    public <init>();
}

# Preserve Adhan prayer-time library enums/API cleanly.
-keep class com.batoulapps.adhan.** { *; }
-keepclassmembers enum com.batoulapps.adhan.** {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}

# Preserve Android component subclasses instantiated by the OS.
-keep public class * extends android.service.wallpaper.WallpaperService
-keep public class * extends android.appwidget.AppWidgetProvider
-keep public class * extends android.content.BroadcastReceiver
-keep public class * extends android.content.ContentProvider
