# R8 / ProGuard keep rules for Cadence (Kotlin Serialization, XMLUtil, Ktor, Media3, Room)

# Kotlinx Serialization
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class app.podiumpodcasts.podium.**$$serializer { *; }
-keepclassmembers class app.podiumpodcasts.podium.** {
    *** Companion;
}
-keepclasseswithmembers class app.podiumpodcasts.podium.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# XMLUtil OPML serialization models
-keep class app.podiumpodcasts.podium.api.opml.** { *; }
-keep class app.podiumpodcasts.podium.api.rss.** { *; }
-keep class app.podiumpodcasts.podium.api.apple.** { *; }
-keep class app.podiumpodcasts.podium.api.directory.** { *; }
-keep class app.podiumpodcasts.podium.api.model.** { *; }
-keep class app.podiumpodcasts.podium.api.sync.** { *; }
-keep class app.podiumpodcasts.podium.ui.navigation.** { *; }
-keep class app.podiumpodcasts.podium.ui.DetailPaneKey** { *; }
-keep class app.podiumpodcasts.podium.ui.route.settings.** { *; }

# Keep Parcelize & Room models
-keep class app.podiumpodcasts.podium.api.db.model.** { *; }

# Avoid R8 warnings on optional Ktor / SLF4J / OkHttp / XMLUtil reflection targets
-dontwarn org.slf4j.**
-dontwarn io.ktor.**
-dontwarn nl.adaptivity.**
-dontwarn kotlinx.serialization.**
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn java.lang.invoke.**
-dontwarn javax.xml.**

# Vosk + JNA native bindings (vosk-android AAR ships no consumer proguard rules)
-keep class org.vosk.** { *; }
-keep class com.sun.jna.** { *; }
-keep class * implements com.sun.jna.** { *; }
-keepclassmembers class * extends com.sun.jna.Structure {
    public <fields>;
}
-dontwarn com.sun.jna.**
-dontwarn java.awt.**
-keep class app.podiumpodcasts.podium.api.transcription.** { *; }