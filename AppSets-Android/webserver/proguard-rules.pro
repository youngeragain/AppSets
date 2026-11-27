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
-keep class xcj.app.web.webserver.base.**{ *; }
-keep class xcj.app.web.webserver.interfaces.**{ *; }

# Netty loads these through reflection / ServiceLoader. Keep only the
# reflective entry points instead of the whole io.netty tree so R8 can
# shrink unused transports, codecs and handlers.
-keep class io.netty.util.internal.logging.**{ *; }
-keep class io.netty.util.internal.PlatformDependent*{ *; }
-keep class io.netty.util.internal.NativeLibraryLoader{ *; }
-keep class io.netty.resolver.dns.**{ *; }

# Netty's ResourceLeakDetector enumerates these methods by name at runtime.
# Without the members R8 removes/renames them and the static initializer throws
# IllegalArgumentException("Can't find '[toLeakAwareBuffer]' in ...").
-keepclassmembers class io.netty.buffer.AbstractByteBufAllocator {
    static *** toLeakAwareBuffer(...);
}
-keepclassmembers class io.netty.buffer.AdvancedLeakAwareByteBuf {
    *** touch(...);
    static *** recordLeakNonRefCountingOperation(...);
}
-keepclassmembers class io.netty.util.ReferenceCountUtil {
    static *** touch(...);
}
