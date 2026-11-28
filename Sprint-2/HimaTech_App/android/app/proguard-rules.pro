# ONNX Runtime's native code (JNI) finds its Java classes and methods by their original names
# (e.g. ai.onnxruntime.TensorInfo). If R8 renames or removes them, inference aborts the app with
# "JNI DETECTED ERROR IN APPLICATION: java_class == null". Keep the whole package as is.
-keep class ai.onnxruntime.** { *; }
-keepclassmembers class ai.onnxruntime.** { *; }
-dontwarn ai.onnxruntime.**
