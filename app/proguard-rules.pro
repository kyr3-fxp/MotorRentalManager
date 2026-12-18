# Keep Kotlin Serialization route classes
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep @kotlinx.serialization.Serializable class com.motorrental.** { *; }
-keepclassmembers class com.motorrental.core.navigation.** { *; }

# Keep Room entities & WorkManager workers
-keep class * extends androidx.room.RoomDatabase { *; }
-keep class com.motorrental.data.worker.** { *; }
