-keep class id.biz.skalades.roxy.data.model.** { *; }
-keep class id.biz.skalades.roxy.BuildConfig { *; }
-keepattributes Signature, InnerClasses, EnclosingMethod
-keepattributes *Annotation*
-keepattributes RuntimeVisibleAnnotations, RuntimeVisibleParameterAnnotations

# Retrofit service interfaces
-keep interface id.biz.skalades.roxy.core.network.RoxyApiService { *; }
-keep,allowobfuscation,allowshrinking interface retrofit2.Call
-keep,allowobfuscation,allowshrinking class retrofit2.Response
-keep,allowobfuscation,allowshrinking class kotlin.coroutines.Continuation

# Gson TypeTokens & serialized fields
-keepclassmembers class * {
    @com.google.gson.annotations.SerializedName <fields>;
}

-dontwarn okhttp3.**
-dontwarn retrofit2.**
-dontwarn javax.annotation.**
