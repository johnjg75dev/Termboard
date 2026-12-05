# Termboard release (R8) rules.

# --- Kotlin / coroutines ------------------------------------------------------
-keepattributes Signature, InnerClasses, EnclosingMethod, *Annotation*
-keepclassmembers class kotlinx.coroutines.** { volatile <fields>; }
-dontwarn kotlinx.coroutines.**

# --- Hilt / Dagger ------------------------------------------------------------
-dontwarn dagger.hilt.**
-keep,allowobfuscation @interface dagger.hilt.**
-keep class dagger.hilt.** { *; }
-keep class javax.inject.** { *; }
-keep class * extends dagger.hilt.android.internal.managers.ViewComponentManager$FragmentContextWrapper

# ViewModels constructed by Hilt
-keep class * extends androidx.lifecycle.ViewModel { <init>(...); }

# --- Room ---------------------------------------------------------------------
-keep class * extends androidx.room.RoomDatabase
-dontwarn androidx.room.paging.**

# --- Input method service -----------------------------------------------------
# Instantiated by the framework from the manifest.
-keep class com.alphabitlabs.termboard.TermboardApplication { *; }
-keep class com.alphabitlabs.termboard.MainActivity { *; }
-keep class com.alphabitlabs.termboard.ime.TermboardIME { *; }
-keep class com.alphabitlabs.termboard.ime.BootReceiver { *; }

# --- Compose ------------------------------------------------------------------
-dontwarn androidx.compose.**

# --- DataStore -----------------------------------------------------------------
-keep class androidx.datastore.** { *; }

# --- Timber -------------------------------------------------------------------
-dontwarn org.jetbrains.annotations.**
