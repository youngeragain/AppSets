-keep class xcj.app.share.purple_module.ComposeEventListener{ *; }

-keep class xcj.app.share.base.DeviceIP{ *; }
-keep,allowobfuscation interface xcj.app.share.http.api.** { *; }
-keep,allowobfuscation class xcj.app.share.http.model.**
-keepclassmembers class xcj.app.share.http.model.** { <fields>; }
