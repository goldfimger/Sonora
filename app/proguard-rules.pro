# Keep Room database schema & entities
-keep class com.example.data.local.** { *; }

# Keep domain models serialized or referenced by Room/UI
-keep class com.example.domain.model.** { *; }

# Keep WebView callback stability
-keepattributes *Annotation*
-keepattributes Signature,InnerClasses,EnclosingMethod
-keepattributes SourceFile,LineNumberTable
