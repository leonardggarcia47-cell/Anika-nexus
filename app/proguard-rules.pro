# ANIKA INCORPORATED — R8 / ProGuard Keep Rules for ANIKA Mobile AI Studio (SDK 36)

# Preserve source file names and line numbers for crash & Firestore diagnostics
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile
-keepattributes Signature,*Annotation*,InnerClasses,EnclosingMethod

# Keep BuildConfig metadata inspected at runtime
-keep class com.example.BuildConfig { *; }

# Kotlin Coroutines & Metadata
-keepnames class kotlinx.coroutines.internal.MainDispatcherFactory {}
-keepnames class kotlinx.coroutines.CoroutineExceptionHandler {}
-dontwarn kotlinx.coroutines.flow.**

# Moshi JSON reflection & generated adapters (used by BaseDevWorkspaceEngine, StudioWorkbenchEngine, CompanyOpsToolsEngine)
-keepclassmembers class * {
    @com.squareup.moshi.FromJson <methods>;
    @com.squareup.moshi.ToJson <methods>;
}
-keep @com.squareup.moshi.JsonClass class * { *; }
-keep class com.example.domain.** { *; }

# Room database entities & generated implementations
-keep class com.example.data.local.** { *; }
-keep class * extends androidx.room.RoomDatabase
-keep @androidx.room.Entity class *

# Firebase Firestore POJOs & Auth / App Check classes
-keep class com.example.data.firestore.** { *; }
-keepattributes Exceptions
-dontwarn javax.annotation.**
-dontwarn org.codehaus.mojo.animal_sniffer.IgnoreJRERequirement

# Web3j / BouncyCastle cryptographic helpers (non-custodial ABI & Keccak-256 hashing)
-dontwarn org.web3j.**
-dontwarn org.bouncycastle.**
-keep class org.web3j.crypto.** { *; }

# ZXing QR utilities
-keep class com.google.zxing.** { *; }
