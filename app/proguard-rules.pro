# Moshi (https://github.com/square/moshi)
-keepclasseswithmembers class * {
    @com.squareup.moshi.FromJson <methods>;
    @com.squareup.moshi.ToJson <methods>;
}
-keepnames @com.squareup.moshi.JsonClass class *
-keepclassmembers class * {
    @com.squareup.moshi.JsonClass *;
}

# Moshi generated adapters are looked up by name at runtime
-keepnames class **$$JsonAdapter

# kotlin-reflect (used by Moshi's KotlinJsonAdapterFactory)
-keep class kotlin.reflect.jvm.internal.** { *; }
-dontwarn kotlin.reflect.jvm.internal.**

-dontwarn org.jetbrains.annotations.**
