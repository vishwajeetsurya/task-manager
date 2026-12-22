# Project ProGuard / R8 keep rules for Udaya (com.udaya.habittracker)

# Preserve source line numbers for readable crash reports
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod

# Room Database & Entities
-keep class * extends androidx.room.RoomDatabase { *; }
-keep @androidx.room.Entity class * { *; }
-keep class com.example.data.local.** { *; }
-keep class com.example.data.model.** { *; }
-dontwarn androidx.room.paging.**

# Hilt / Dagger
-keep class dagger.hilt.** { *; }
-keep class javax.inject.** { *; }
-keep @dagger.hilt.android.HiltAndroidApp class * { *; }
-keep @dagger.hilt.android.AndroidEntryPoint class * { *; }
-keep @androidx.hilt.work.HiltWorker class * { *; }

# WorkManager
-keep class * extends androidx.work.ListenableWorker {
    public <init>(android.content.Context, androidx.work.WorkerParameters);
}
-keep class com.example.worker.** { *; }

# kotlinx.serialization (JSON Backup DTOs & Type-Safe Navigation Routes)
-keepattributes RuntimeVisibleAnnotations,AnnotationDefault
-keepclassmembers class * {
    *** Companion;
}
-keepclasseswithmembers class * {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep @kotlinx.serialization.Serializable class * { *; }
-keep class com.example.data.backup.** { *; }
-keep class com.example.ui.navigation.** { *; }

# Alarm Service, Receivers & Full-Screen Activity
-keep class com.example.alarm.** { *; }
-keep class * extends android.app.Service { *; }
-keep class * extends android.content.BroadcastReceiver { *; }
-keep class com.example.alarm.AlarmActivity { *; }

# DataStore & Coroutines
-dontwarn kotlinx.coroutines.**
-dontwarn androidx.datastore.**
