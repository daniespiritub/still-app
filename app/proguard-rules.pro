# Shizuku binder classes are looked up by name.
-keep class rikka.shizuku.** { *; }
-keep class moe.shizuku.** { *; }
# libadb-android: pairing reaches Conscrypt by reflection and spake2 through JNI.
-keep class io.github.muntashirakon.adb.** { *; }
-keep class io.github.muntashirakon.crypto.** { *; }
-keep class org.lsposed.hiddenapibypass.** { *; }
# Still's helper is started by name with app_process.
-keep class io.github.stillapp.android.Helper { public static void main(java.lang.String[]); }
