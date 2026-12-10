# Keep @Keep annotated classes and members (Firestore DTOs, JSON adapters)
-keep class androidx.annotation.Keep
-keep @androidx.annotation.Keep class * { *; }
-keepclassmembers class * {
    @androidx.annotation.Keep *;
}

# Zing Music Firestore & API DTO models
-keep class com.example.model.** { *; }
-keep class com.example.data.remote.*Response { *; }
-keep class com.example.data.remote.*Request { *; }
-keep class com.example.data.remote.BackendMusicItem { *; }

# Retrofit & Moshi codegen adapters
-keepattributes Signature,InnerClasses,EnclosingMethod
-keepattributes RuntimeVisibleAnnotations,RuntimeVisibleParameterAnnotations
-keepclassmembers class * {
    @com.squareup.moshi.* <fields>;
    @com.squareup.moshi.* <methods>;
}
-keep class * extends com.squareup.moshi.JsonAdapter { *; }

# Kotlin Serialization routes
-keepattributes *Annotation*,InnerClasses
-dontnote kotlinx.serialization.SerializationKt
-keep,includedescriptorclasses class com.example.navigation.**$$serializer { *; }
-keepclassmembers class com.example.navigation.** {
    *** Companion;
}

# Room & Media3
-keep class * extends androidx.room.RoomDatabase
-dontwarn org.bouncycastle.**
-dontwarn org.conscrypt.**
-dontwarn org.openjsse.**
