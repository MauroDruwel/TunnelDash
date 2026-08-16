# Moshi (https://github.com/square/moshi)
-keepclasseswithmembers class * {
    @com.squareup.moshi.FromJson <methods>;
    @com.squareup.moshi.ToJson <methods>;
}
-keepnames @com.squareup.moshi.JsonClass class *

# Keep everything (including metadata) for Moshi models so the
# reflection-based KotlinJsonAdapterFactory can map constructor params.
-keep @com.squareup.moshi.JsonClass class * {
    *;
}

# kotlin-reflect (used by Moshi's KotlinJsonAdapterFactory) needs the
# constructor parameter metadata and Kotlin @Metadata annotation.
-keepattributes RuntimeVisibleAnnotations, RuntimeVisibleParameterAnnotations, RuntimeInvisibleAnnotations, RuntimeInvisibleParameterAnnotations, AnnotationDefault, MethodParameters, Signature, InnerClasses, EnclosingMethod
-keep class kotlin.Metadata { *; }
-keep class kotlin.reflect.jvm.internal.** { *; }
-dontwarn kotlin.reflect.jvm.internal.**

-dontwarn org.jetbrains.annotations.**
