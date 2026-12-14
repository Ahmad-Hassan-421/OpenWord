# OpenWord ProGuard / R8 rules
-keepattributes Signature, InnerClasses, EnclosingMethod
-keepattributes RuntimeVisibleAnnotations, RuntimeVisibleParameterAnnotations

# Kotlinx Serialization
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.SerializationKt
-keep,includedescriptorclasses class com.openword.app.**$$serializer { *; }
-keepclassmembers class com.openword.app.** {
    *** Companion;
}
-keepclasseswithmembers class com.openword.app.** {
    kotlinx.serialization.KSerializer serializer(...);
}
