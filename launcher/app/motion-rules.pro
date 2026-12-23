# Keep launcher class names and the JNI entry point. R8 may shorten other member names.
-keep,allowshrinking,allowoptimization class com.gathin.tvhome.**
-keepclasseswithmembernames,includedescriptorclasses class * { native <methods>; }
