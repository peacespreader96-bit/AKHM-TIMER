# AKHM (com.akhm.study) — Lean R8 configuration
-repackageclasses 'a'
-allowaccessmodification

# Strip debug and verbose logs from release builds
-assumenosideeffects class android.util.Log {
    public static int d(...);
    public static int v(...);
    public static int i(...);
}

-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile
