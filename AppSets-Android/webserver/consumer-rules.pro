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
