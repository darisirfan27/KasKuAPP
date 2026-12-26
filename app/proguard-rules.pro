# Keep KasKu Firestore data models for reflection-based deserialization
-keep @androidx.annotation.Keep class * { *; }
-keep class com.example.model.** { *; }

# Keep Firebase / Google Credential Manager reflection classes
-keepattributes Signature, *Annotation*
-keepclassmembers class * {
    @com.google.firebase.firestore.PropertyName <fields>;
    @com.google.firebase.firestore.PropertyName <methods>;
    @com.google.firebase.firestore.DocumentId <fields>;
    @com.google.firebase.firestore.ServerTimestamp <fields>;
}
