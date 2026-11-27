# APK Packaging / R8 Optimization

## Baseline

Release configuration already had:

```kotlin
isMinifyEnabled = true
isShrinkResources = true
```

The measured `fullRelease` APK before this pass was about **15 MB**.
After all packaging changes, including replacing bundled ML Kit barcode scanning
with ZXing, Media3 and keep-rule cleanup, the APK is **5,962,001 bytes**.

## Implemented changes

### 1. Resource configuration narrowing

`app/build.gradle.kts`:

```kotlin
resourceConfigurations += listOf("en", "zh")
```

The app only ships English and Simplified Chinese resources. This removes
unused library translations.

`resources.arsc` dropped from **2.06 MB → 365 KB**.

### 2. Optimized resource shrinking

`gradle.properties`:

```properties
android.r8.optimizedResourceShrinking=true
```

This lets R8/resource shrinker use the optimized resource shrinking pipeline.

### 3. Jetifier disabled

```properties
android.enableJetifier=false
```

The project has no remaining `android.support.*` library dependencies; the only
`android.support.FILE_PROVIDER_PATHS` occurrence is a metadata key, not a
library. Disabling Jetifier avoids rewriting library bytecode.

### 4. Packaging excludes

Added excludes for files that are not usable on Android:

```kotlin
"/META-INF/native/**",
"/META-INF/native-image/**",
"/META-INF/**/LICENSE*",
"/META-INF/**/NOTICE*",
"/META-INF/LICENSE*",
"/META-INF/NOTICE*",
"/META-INF/DEPENDENCIES",
"/META-INF/*.md"
```

Removed Netty's macOS JNI libraries, GraalVM native-image metadata and
duplicate license/notice files.

### 5. `compose_share` keep rules narrowed

`compose_share/consumer-rules.pro` previously kept the entire module:

```text
-keep class xcj.app.compose_share.**{ *; }
```

Now it keeps only reflective/dynamic entry points:

```text
-keep class xcj.app.compose_share.dynamic.**{ *; }
-keep class xcj.app.compose_share.purple_module.ComposeEventListener{ *; }
```

`ComposeEventListener` is referenced by `purple_info/.../definition.json`, and
the dynamic package contains classes loaded by name. Other Compose UI classes
are now available to R8 for shrinking/obfuscation.

### 6. Netty keep rules narrowed

`webserver/consumer-rules.pro` previously kept all of Netty:

```text
-keep class io.netty.**{ *; }
```

This kept 3283 Netty classes. The blanket rule was replaced with targeted keeps
for reflective entry points only:

```text
-keep class io.netty.util.internal.logging.**{ *; }
-keep class io.netty.util.internal.PlatformDependent*{ *; }
-keep class io.netty.util.internal.NativeLibraryLoader{ *; }
-keep class io.netty.resolver.dns.**{ *; }
```

Kept `io.netty.*` classes dropped **3283 → 676**.

The release APK dropped from **13.27 MB → 12.06 MB** after this change.

### 7. ML Kit barcode replaced with ZXing

Removed:

```text
com.google.mlkit:barcode-scanning
androidx.camera:camera-mlkit-vision
```

This removed:

- `lib/arm64-v8a/libbarhopper_v3.so` (4.95 MB)
- `assets/mlkit_barcode_models/*.tflite` (about 0.88 MB)

Replacement:

```text
com.google.zxing:core:3.5.4
```

New `BarcodeAnalyzer`:

- consumes CameraX `ImageProxy` directly;
- reads the Y plane without allocating a Bitmap per frame;
- decodes with `PlanarYUVLuminanceSource` + `HybridBinarizer`;
- enables only `BarcodeFormat.QR_CODE`;
- debounces duplicate scans for 1.2 seconds;
- posts the result back on the main executor.

This change alone reduced the release APK from **12.06 MB to about 5.8 MB**.

## Measured result

```text
Before optimization: about 15 MB
After resource/R8/packaging changes: 12,062,699 bytes
After ZXing migration: 6,030,619 bytes
After PublicSuffixDatabase removal: 5,987,997 bytes (about 6.0 MB)
After Media3/Gson/Room keep narrowing: 5,962,001 bytes (about 5.9 MB)
```

Current largest entries (after ZXing migration):

| Entry                                         |    Size |
|-----------------------------------------------|--------:|
| classes.dex                                   | 10.4 MB |
| resources.arsc                                |  360 KB |
| PublicSuffixDatabase.list                     |  133 KB |
| lib/arm64-v8a/libimage_processing_util_jni.so |   32 KB |
| AndroidManifest.xml                           |   25 KB |

## Completed keep-rule narrowing

### 8. Media3 private-field reflection removed

`appsets/.../PlayerViewKTX.kt` no longer reads or writes private fields of
`PlayerView`, `PlayerControlView` or `PlayerControlViewLayoutManager`. The
controller is now found through `R.id.exo_controller`, and the custom time bar
and buffering view are supplied by resource overlays of the Media3 controller
layout:

```text
appsets/src/main/res/layout/exo_player_control_view.xml
appsets/src/main/res/layout/exo_player_view.xml
```

Custom views inflated from XML must forward `AttributeSet` to the `View`
superclass. Otherwise `android:id` is never applied, `findViewById` returns
`null`, and Media3 silently falls back to a detached/none time bar:

```kotlin
class DesignComposedTimeBar @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0,
) : FrameLayout(context, attrs, defStyleAttr), TimeBar
```

The private-field keeps for Media3 were removed from both the consumer and
module rule files. The custom views keep their class names because they are
referenced from XML.

### 9. Gson / Retrofit / Room rules narrowed

Before:

```text
-keep class xcj.app.appsets.server.**{ *; }
-keep class xcj.app.appsets.im.message.**{ *; }
-keep class xcj.app.appsets.im.model.**{ *; }
-keep class xcj.app.appsets.db.room.entity.**{ *; }
-keep class xcj.app.share.http.model.**{ *; }
-keep class xcj.app.starter.foundation.http.**{ *; }
```

After:

```text
-keep,allowobfuscation class xcj.app.appsets.server.model.**
-keepclassmembers class xcj.app.appsets.server.model.** { <fields>; }
-keep,allowobfuscation interface xcj.app.appsets.server.api.** { *; }
-keep,allowobfuscation class xcj.app.appsets.im.message.**
-keepclassmembers class xcj.app.appsets.im.message.** { <fields>; }
-keep,allowobfuscation class xcj.app.appsets.im.model.**
-keepclassmembers class xcj.app.appsets.im.model.** { <fields>; }
-keep,allowobfuscation interface xcj.app.share.http.api.** { *; }
-keep,allowobfuscation class xcj.app.share.http.model.**
-keepclassmembers class xcj.app.share.http.model.** { <fields>; }
-keep,allowobfuscation class xcj.app.starter.foundation.http.**
-keepclassmembers class xcj.app.starter.foundation.http.** { <fields>; }
```

Room entities no longer have a blanket keep. Room's own consumer rule keeps
`* extends RoomDatabase` (including `AppDatabase_Impl`), and generated DAOs
reference entity fields directly.

`xcj.app.share.http.controller.**` was also removed; it is reached directly from
code.

Field names remain stable for Gson because `<fields>` is kept without
`allowobfuscation`; class names may still be obfuscated. `Signature` and
annotation attributes remain enabled.

### 10. Netty reflection keeps (release IM connection)

R8 and Netty interact badly because Netty resolves several constructors,
methods and fields by name at runtime instead of through direct references.
After the keep rules were narrowed, release smoke tests hit, in order:

```text
java.lang.IllegalArgumentException: Can't find '[toLeakAwareBuffer]' in ...
Class x85 does not have a public non-arg constructor
java.lang.NoSuchMethodException: ...acquireFenceFallback
java.lang.NoSuchFieldException: No field next in class ...
```

The failures map to:

- `io.netty.channel.socket.nio.NioSocketChannel` (mapped to `x85`) being
  instantiated by `ReflectiveChannelFactory`, which requires a public no-arg
  constructor;
- `ConcurrentSkipListIntObjMultimap` resolving `acquireFenceFallback` through
  `MethodHandles` and using `AtomicReferenceFieldUpdater` on `head`, `next`,
  `val` and `right`;
- `AdaptivePoolingAllocator` using `Atomic*FieldUpdater` on `nextInLine` and
  `state`;
- `ResourceLeakDetector` enumerating leak-aware factory methods by name.

Keeping single members became whack-a-mole, so the final rule keeps the members
of every reachable Netty class while still letting R8 remove unused transports
and codecs:

```text
-keepclassmembers class io.netty.** { *; }
```

Measured effect on the full release APK:

- full `-keep class io.netty.** { *; }`: 7,175,807 bytes;
- `-keepclassmembers class io.netty.** { *; }`: 6,520,179 bytes.

With the narrower rule the release build connects to the RabbitMQ broker,
declares the user/group exchanges, sends a message and consumes a received
message. The older targeted leak-detector rules in `webserver` consumer rules
remain harmless but are now subsumed by this rule.

## Remaining high-value opportunities

### A. App Bundle / ABI splits

The current APK is an arm64-only universal APK. Publishing as an Android App
Bundle lets the store split by ABI, language and density. This is a distribution
optimization rather than an APK code change, but it reduces download size
without changing the app.

### B. Strict full-mode keep validation

`android.r8.strictFullModeForKeepRules` is currently `false`. Turning it on does
not directly shrink more, but it surfaces keep rules that reference missing
classes and helps prevent silent over-keeping. Enable it in a separate
validation build after the model keep rules are migrated.

## Verification

```text
:appsets:testDevDebugUnitTest  BUILD SUCCESSFUL（QR decode unit test passed）
:share:testDebugUnitTest       BUILD SUCCESSFUL（7 tests, 0 failures）
:app:assembleDevDebug          BUILD SUCCESSFUL
:app:assembleFullRelease       BUILD SUCCESSFUL（6,503,485 bytes）
```

The release APK is unsigned because `keystore.properties` is not present. For
smoke testing only, the unsigned APK was aligned and signed with the local debug
keystore, then installed on a Pixel 7 Pro. The `.dev` package was removed with
`pm uninstall -k` first because both builds declare the shared
`xcj.app.appsets.provider` authority; the data directory was preserved and the
`.dev` APK was reinstalled afterwards.

Release smoke test coverage:

- application start and Room initialization (`AppDatabase_Impl`);
- public feed parsing with obfuscated Gson models (`MediaContent` plus nested
  `UserInfo`);
- MediaFall playback with the custom controller layout;
- custom time bar position/duration updates (`00:09 / 04:49`);
- slider seek to `03:23` with the scrub listener wired to the player;
- signed `.dev` release installed over the debug `.dev` build with preserved
  data: real `UserInfo` / `GroupInfo` models, Room-backed sessions, text
  message generation and persistence through `FlatImMessage`, and a successful
  Netty/RabbitMQ startup after the leak-detector keep fix.
