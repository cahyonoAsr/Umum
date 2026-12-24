# =============================================================================
# ProGuard / R8 Full Mode Rules — UmumRsmpp (RS Mitra Plumbon Patrol)
# =============================================================================
# AGP automatically emits mapping.txt, seeds.txt, usage.txt, and configuration.txt
# into app/build/outputs/mapping/release/ for crash retracing & Play Console upload.

# -----------------------------------------------------------------------------
# 1. Stack Traces, Metadata & Source File Obfuscation
# -----------------------------------------------------------------------------
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile
-keepattributes Signature,InnerClasses,EnclosingMethod,*Annotation*

# -----------------------------------------------------------------------------
# 2. AndroidX @Keep Annotations
# -----------------------------------------------------------------------------
-keep @androidx.annotation.Keep class * { *; }
-keepclassmembers class * {
    @androidx.annotation.Keep *;
}

# -----------------------------------------------------------------------------
# 3. Firebase Firestore Models & Domain Enums (Reflection-Safe in R8 Full Mode)
# -----------------------------------------------------------------------------
-keep @com.google.firebase.firestore.IgnoreExtraProperties class * { *; }

-keepclassmembers class com.example.data.** {
    @com.google.firebase.firestore.DocumentId <fields>;
    @com.google.firebase.firestore.ServerTimestamp <fields>;
    @com.google.firebase.firestore.PropertyName <fields>;
    @com.google.firebase.firestore.PropertyName <methods>;
    @com.google.firebase.firestore.Exclude <fields>;
    @com.google.firebase.firestore.Exclude <methods>;
}

# Preserve Kotlin enum lookup helpers used by domain parsers (fromRaw / valueOf)
-keepclassmembers enum com.example.data.** {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}

# -----------------------------------------------------------------------------
# 4. Room Database (7-Layer Offline Cache)
# -----------------------------------------------------------------------------
-keep class * extends androidx.room.RoomDatabase {
    <init>();
}

# -----------------------------------------------------------------------------
# 5. Safe Stripping of Verbose & Debug Logs in Release Builds
#    (Preserves Log.i / Log.w / Log.e for real operational diagnostics)
# -----------------------------------------------------------------------------
-assumenosideeffects class android.util.Log {
    public static int v(...);
    public static int d(...);
}

# -----------------------------------------------------------------------------
# 6. Jetpack Credential Manager & Google Sign-In (R8 Full Mode Safety)
# -----------------------------------------------------------------------------
-keep class androidx.credentials.** { *; }
-keep class com.google.android.libraries.identity.googleid.** { *; }

# -----------------------------------------------------------------------------
# 7. Optimization & Third-Party Compatibility
# -----------------------------------------------------------------------------
-allowaccessmodification
-repackageclasses ''

# Silence harmless optional compile-time annotation references from transitive deps
-dontwarn com.google.errorprone.annotations.**
-dontwarn javax.annotation.**
-dontwarn org.checkerframework.**
-dontwarn org.codehaus.mojo.animal_sniffer.**
