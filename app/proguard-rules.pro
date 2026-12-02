# Preserve Firestore data model constructors and fields under R8 minification
-keepclassmembers class com.example.model.** {
    <init>(...);
    *;
}
-keepattributes Signature,InnerClasses,EnclosingMethod
