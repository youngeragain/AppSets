-keepattributes Signature

-keep,allowobfuscation class xcj.app.appsets.server.model.**
-keepclassmembers class xcj.app.appsets.server.model.** { <fields>; }
-keep,allowobfuscation interface xcj.app.appsets.server.api.** { *; }
-keep class xcj.app.appsets.purple_module.AndroidInitEventListener{ *; }
-keep class xcj.app.appsets.purple_module.PurpleContextAware{ *; }
-keep,allowobfuscation class xcj.app.appsets.im.message.**
-keepclassmembers class xcj.app.appsets.im.message.** { <fields>; }
-keep,allowobfuscation class xcj.app.appsets.im.model.**
-keepclassmembers class xcj.app.appsets.im.model.** { <fields>; }

-keepclassmembers class * implements android.os.Parcelable {
   public static final android.os.Parcelable$Creator CREATOR;
}

# Netty looks up constructors, fields and methods by name at runtime
# (ReflectiveChannelFactory, AtomicReferenceFieldUpdater, MethodHandles and the
# leak detector). Obfuscating or shrinking those members makes RabbitMQ fail to
# open a connection in release builds. Keep the members of reachable Netty
# classes while still allowing R8 to remove unused transports and codecs.
-keepclassmembers class io.netty.** { *; }
