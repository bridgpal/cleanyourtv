# Android's generated rules keep manifest components and inflated views by name.
# Allow R8 to shorten internal class names. Rust resolves these entry points by JNI name.
-keepclasseswithmembernames,includedescriptorclasses class * { native <methods>; }
