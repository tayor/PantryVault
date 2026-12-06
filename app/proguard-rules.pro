# Keep Kotlin metadata and coroutines
-keepattributes *Annotation*, Signature, InnerClasses, EnclosingMethod
-keep class kotlin.Metadata { *; }

# AndroidX Room
-keep class * extends androidx.room.RoomDatabase
-dontwarn androidx.room.paging.**

# AndroidX WorkManager
-keep class * extends androidx.work.Worker
-keep class * extends androidx.work.CoroutineWorker
-keep class * extends androidx.work.ListenableWorker {
    public <init>(android.content.Context, androidx.work.WorkerParameters);
}

# Moshi & KotlinJsonAdapterFactory
-keepclasseswithmembers class * {
    @com.squareup.moshi.* <methods>;
}
-keep @com.squareup.moshi.JsonClass class * { *; }
-keep class **JsonAdapter { *; }
-keep class app.pantryvault.android.**model** { *; }
-keep class app.pantryvault.android.data.backup.** { *; }
-keep class app.pantryvault.android.data.db.** { *; }
-keep class app.pantryvault.android.data.model.** { *; }

# ZXing Core
-dontwarn com.google.zxing.**

# Jetpack Glance AppWidget
-keep class * extends androidx.glance.appwidget.GlanceAppWidget
-keep class * extends androidx.glance.appwidget.GlanceAppWidgetReceiver
-keep class * extends androidx.glance.appwidget.action.ActionCallback {
    public <init>();
}

# Preserve enum values()/valueOf() for Room TypeConverters and serialization
-keepclassmembers enum * {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}
-dontwarn kotlin.reflect.**
