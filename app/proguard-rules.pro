# Amazon uses runtime discovery, and native speech bindings rely on exact member names.
-keep class com.amazon.** { *; }
-keep class com.sun.jna.** { *; }
-keep class org.vosk.** { *; }
-keep class com.presentavio.Model { public <init>(android.app.Application); }
-keep class com.presentavio.Studio_Impl { public <init>(); }
-keepattributes Signature,InnerClasses,EnclosingMethod,*Annotation*
# Keep application stack traces actionable without a mapping service.
-dontobfuscate

# JNA desktop-only handles and Amazon Simple Sign-In's source annotation are absent on Android.
-dontwarn java.awt.Component
-dontwarn java.awt.GraphicsEnvironment
-dontwarn java.awt.HeadlessException
-dontwarn java.awt.Window
-dontwarn lombok.NonNull
