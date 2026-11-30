# =============================================
# Room Database
# =============================================
-keep class * extends androidx.room.RoomDatabase { *; }
-keep @androidx.room.Entity class * { *; }
-keep @androidx.room.Dao interface * { *; }
-keep @androidx.room.Database class * { *; }
-dontwarn androidx.room.**

# =============================================
# Kotlin Internals (prevent R8 from breaking
# stdlib classes used by Room-generated code)
# =============================================
-keep class kotlin.Metadata { *; }
-keep class kotlin.text.** { *; }
-keep class kotlin.collections.** { *; }
-keep class kotlin.coroutines.** { *; }
-dontwarn kotlin.**

# =============================================
# Kotlinx Coroutines
# =============================================
-keep class kotlinx.coroutines.** { *; }
-dontwarn kotlinx.coroutines.**

# =============================================
# Media3 / ExoPlayer
# =============================================
-keep class androidx.media3.** { *; }
-dontwarn androidx.media3.**

# =============================================
# Coil
# =============================================
-keep class coil.** { *; }
-dontwarn coil.**

# =============================================
# General Android
# =============================================
-keepattributes *Annotation*
-keepattributes SourceFile,LineNumberTable
