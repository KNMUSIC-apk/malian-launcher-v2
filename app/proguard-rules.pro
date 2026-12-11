# Malian Launcher giữ nguyên code vì cần JNI + reflection từ native
-keepclasseswithmembernames class * { native <methods>; }
-keep class vn.malian.launcher.** { *; }
