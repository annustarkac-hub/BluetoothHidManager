# ---------------------------------------------------------------------------
# BT Barcode Scanner — R8 rules
# ML Kit, CameraX, Compose, DataStore and Coroutines ship their own consumer
# rules inside their AARs; the rules below are belt-and-braces for the parts
# that are reached via reflection / JNI.
# ---------------------------------------------------------------------------

# ML Kit bundled barcode model (JNI into libbarhopper)
-keep class com.google.mlkit.vision.barcode.** { *; }
-keep class com.google.android.gms.internal.mlkit_vision_barcode_bundled.** { *; }
-dontwarn com.google.mlkit.**

# Kotlin coroutines (ServiceLoader-discovered dispatchers / exception handlers)
-keepnames class kotlinx.coroutines.internal.MainDispatcherFactory {}
-keepnames class kotlinx.coroutines.CoroutineExceptionHandler {}
-dontwarn kotlinx.coroutines.**

# DataStore preferences (protobuf-lite generated classes)
-keepclassmembers class * extends androidx.datastore.preferences.protobuf.GeneratedMessageLite {
    <fields>;
}

# Bluetooth HID callback is invoked by the framework
-keep class * extends android.bluetooth.BluetoothHidDevice$Callback { *; }

# Keep line numbers for readable crash traces
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile
