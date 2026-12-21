# Gitgut R8 rules. Most AndroidX libraries ship consumer rules; these cover reflection and
# kotlinx.serialization entry points used by widgets, workers and cached JSON models.

-keepattributes *Annotation*, InnerClasses, EnclosingMethod, Signature, Exceptions

# kotlinx.serialization generated serializers and @Serializable models.
-keepclassmembers class com.crqch.gitgut.** {
    *** Companion;
}
-keepclasseswithmembers class com.crqch.gitgut.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.crqch.gitgut.**$$serializer { *; }

# Keep serialized model and enum names stable across app updates (cached JSON + widget settings).
-keep class com.crqch.gitgut.config.WidgetConfig { *; }
-keep class com.crqch.gitgut.config.ColorSet { *; }
-keep enum com.crqch.gitgut.config.** { *; }
-keep class com.crqch.gitgut.data.UserStatus { *; }
-keep class com.crqch.gitgut.data.CachedCalendarDto { *; }
-keep class com.crqch.gitgut.data.CachedDayDto { *; }

# WorkManager instantiates workers by reflection.
-keep class * extends androidx.work.ListenableWorker {
    public <init>(...);
}

# Glance receivers are referenced from the manifest.
-keep class com.crqch.gitgut.widget.** extends androidx.glance.appwidget.GlanceAppWidgetReceiver { *; }
