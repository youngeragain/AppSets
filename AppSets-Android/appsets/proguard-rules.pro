# Add project specific ProGuard rules here.
# You can control the set of applied configuration files using the
# proguardFiles setting in build.gradle.
#
# For more details, see
#   http://developer.android.com/guide/developing/tools/proguard.html

# If your project uses WebView with JS, uncomment the following
# and specify the fully qualified class name to the JavaScript interface
# class:
#-keepclassmembers class fqcn.of.javascript.interface.for.webview {
#   public *;
#}

# Uncomment this to preserve the line number information for
# debugging stack traces.
#-keepattributes SourceFile,LineNumberTable

# If you keep the line number information, uncomment this to
# hide the original source file name.
#-renamesourcefileattribute SourceFile
-keepattributes Signature
-keep class xcj.app.appsets.purple_module.AndroidInitEventListener{ *; }
-keep class xcj.app.appsets.purple_module.PurpleContextAware{ *; }
-keep,allowobfuscation class xcj.app.appsets.server.model.**
-keepclassmembers class xcj.app.appsets.server.model.** { <fields>; }
-keep,allowobfuscation interface xcj.app.appsets.server.api.** { *; }
-keep,allowobfuscation class xcj.app.appsets.im.message.**
-keepclassmembers class xcj.app.appsets.im.message.** { <fields>; }
-keep,allowobfuscation class xcj.app.appsets.im.model.**
-keepclassmembers class xcj.app.appsets.im.model.** { <fields>; }

# Netty resolves constructors, fields and methods by name at runtime.
-keepclassmembers class io.netty.** { *; }

-keepclassmembers class * implements android.os.Parcelable {
   public static final android.os.Parcelable$Creator CREATOR;
}
