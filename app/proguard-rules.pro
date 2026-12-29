# Kotlinx Serialization
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.cineplay.app.data.model.**$$serializer { *; }
-keepclassmembers class com.cineplay.app.data.model.** {
    *** Companion;
}

# Firestore models (no-arg constructor & fields)
-keep class com.cineplay.app.data.model.** { *; }

# WebView JS interface (jika dipakai nanti)
-keepclassmembers class * {
    @android.webkit.JavascriptInterface <methods>;
}