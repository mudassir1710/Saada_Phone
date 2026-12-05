# Saada Phone R8 / ProGuard rules
-keepattributes *Annotation*

# Keep kotlinx.serialization models and serializers
-keep,includedescriptorclasses class com.saadaphone.app.data.model.** { *; }
-keepclassmembers class com.saadaphone.app.data.model.**$$serializer { *; }
