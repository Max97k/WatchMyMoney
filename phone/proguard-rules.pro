# kotlinx.serialization DTOs
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt

-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}

-keep,includedescriptorclasses class com.watchmymoney.model.**$$serializer { *; }
-keepclassmembers class com.watchmymoney.model.** {
    *** Companion;
}
-keepclasseswithmembers class com.watchmymoney.model.** {
    kotlinx.serialization.KSerializer serializer(...);
}

-keep,includedescriptorclasses class com.watchmymoney.phone.data.remote.dto.**$$serializer { *; }
-keepclassmembers class com.watchmymoney.phone.data.remote.dto.** {
    *** Companion;
}
-keepclasseswithmembers class com.watchmymoney.phone.data.remote.dto.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# Glance AppWidget receivers & callbacks
-keep public class com.watchmymoney.phone.widget.** { *; }
