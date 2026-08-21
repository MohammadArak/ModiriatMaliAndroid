# ModiriatMali release R8 rules.
# Android/Compose/Room ship their own consumer rules; keep only app classes
# that are instantiated by class name outside normal code references.

# WorkManager may instantiate workers from their persisted class name.
-keep class * extends androidx.work.ListenableWorker {
    public <init>(android.content.Context, androidx.work.WorkerParameters);
}

# Preserve useful metadata for crash traces and Kotlin generic signatures.
-keepattributes SourceFile,LineNumberTable,Signature,*Annotation*,InnerClasses,EnclosingMethod

# Rename source file names in optimized release builds while retaining line mapping.
-renamesourcefileattribute SourceFile
