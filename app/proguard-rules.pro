# Add project specific ProGuard rules here.
# By default, the flags in this file are appended to flags specified
# in {sdk.dir}/tools/proguard/proguard-android.txt

# Chaquopy
-keep class com.chaquo.python.** { *; }
-keep class org.focusguard.app.** { *; }

# Keep Python modules
-keep class org.focusguard.app.python.** { *; }

# MPAndroidChart
-keep class com.github.mikephil.charting.** { *; }

# Room
-keep class * extends androidx.room.RoomDatabase
-keep @androidx.room.Entity class *
-dontwarn androidx.room.paging.**

# Keep native methods
-keepclasseswithmembernames class * {
    native <methods>;
}
