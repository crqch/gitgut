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

# WorkManager initializes its Room database (WorkDatabase_Impl) via reflection at app startup
# (androidx.startup -> WorkManagerInitializer). R8 full mode under AGP 9 can strip the generated
# no-arg constructor, which crashes the release app before the first activity starts.
-keep class * extends androidx.room.RoomDatabase {
    <init>();
}
-keep class androidx.work.impl.WorkDatabase_Impl {
    *;
}

# Glance receivers are referenced from the manifest.
-keep class com.crqch.gitgut.widget.** extends androidx.glance.appwidget.GlanceAppWidgetReceiver { *; }

# Glance keys receivers to providers by GlanceAppWidget::class.java.canonicalName. Without keeping
# the two widget classes separate and named, R8 full mode merges them into one class and
# updateAll()/preview lookups can no longer tell the graph and number widgets apart.
-keep class com.crqch.gitgut.widget.ContributionGraphWidget { *; }
-keep class com.crqch.gitgut.widget.NumberWidget { *; }
