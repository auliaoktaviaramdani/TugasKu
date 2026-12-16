# Konfigurasi ProGuard/R8 untuk aplikasi TugasKu

# Atribut yang dibutuhkan Firestore untuk memetakan dokumen ke class Kotlin
-keepattributes Signature
-keepattributes *Annotation*
-keepattributes InnerClasses,EnclosingMethod

# Model data Firestore: nama class, field, getter/setter, dan constructor
# tidak boleh di-rename atau dihapus oleh R8 (doc.toObject(Task::class.java))
-keep class com.aor.tugasku.Task { *; }