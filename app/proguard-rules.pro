# kotlinx.serialization
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class app.heimspielradar.android.**$$serializer { *; }
-keepclassmembers class app.heimspielradar.android.** {
    *** Companion;
}
-keepclasseswithmembers class app.heimspielradar.android.** {
    kotlinx.serialization.KSerializer serializer(...);
}
