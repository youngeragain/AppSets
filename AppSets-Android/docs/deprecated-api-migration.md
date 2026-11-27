# Deprecated API Inventory & Migration

## Method

Warnings were collected by forcing recompilation:

```bash
gradle --offline :app:assembleDevDebug --rerun-tasks --console=plain
gradle --offline :bard:compileDebugKotlin \
  :connect:bluetooth:compileDebugKotlin \
  :connect:wlan:compileDebugKotlin \
  :view_system:compileDevDebugKotlin \
  :screen_share:compileDebugKotlin \
  --rerun-tasks --console=plain
```

The initial scan found 87 Kotlin/Java warnings across the app build, including
20+ deprecated Android/Compose APIs. After this migration the app-code
deprecation count is **0**.

## Migrated app-code APIs

| Area                           | Old API                                                | Replacement                                                                                                   | Files                                                                                                                                                     |
|--------------------------------|--------------------------------------------------------|---------------------------------------------------------------------------------------------------------------|-----------------------------------------------------------------------------------------------------------------------------------------------------------|
| Compose Material3 bottom sheet | `rememberModalBottomSheetState(skipPartiallyExpanded)` | `rememberBottomSheetState(initialValue = Hidden, enabledValues = ...)`                                        | `BottomSheetContainer.kt`, `ScreenDetailsPage.kt`, `AppSetsShareMainContent.kt`, `AppsPrimaryStylePage.kt`                                                |
| Compose Material3 insets       | `BottomSheetDefaults.windowInsets`                     | `BottomSheetDefaults.modalWindowInsets`                                                                       | `BottomSheetContainer.kt`                                                                                                                                 |
| Compose Material3 slider       | `Slider(value, onValueChange, valueRange, steps)`      | `Slider(state = rememberSyncedSliderState(...), onValueChange = { state.value = it; ... })`                   | `SettingsPage.kt`, `DesignComposedTimeBar.kt`, `ToolContentTransformPage.kt`, `AppsPrimaryStylePage.kt`                                                   |
| Compose foundation drag        | Deprecated `AnchoredDraggableState(...)` constructor   | `AnchoredDraggableState(initialValue)` + `AnchoredDraggableDefaults.flingBehavior(...)` + `settledValue` flow | `SwipContainer.kt`                                                                                                                                        |
| Activity results               | `onActivityResult` / `startActivityForResult`          | `DesignComponentActivity.launchForResult()` backed by `activityResultRegistry`                                | `DesignComponentActivity.kt`, `MainActivity.kt`, `PlatformUseCase.kt`, `MainNaviHostPagesContainer.kt`, `AppSetsVpnActivity.kt`, `AppSetsVpnViewModel.kt` |
| Activity transition            | `overridePendingTransition`                            | `overrideActivityTransition` on API 34+, fallback below 34                                                    | `MainNaviHostPagesContainer.kt`                                                                                                                           |
| Package version                | `PackageInfo.versionCode`                              | `PackageInfoCompat.getLongVersionCode()`                                                                      | `SystemUseCase.kt`                                                                                                                                        |
| Audio recorder                 | `MediaRecorder()`                                      | `MediaRecorder(context)` on API 31+, compatibility fallback                                                   | `DesignRecorder.kt`, `ScreenCaptureService.kt`                                                                                                            |
| Raw metadata bundle            | `Bundle.get(String)` via unused helper                 | Removed unused `getMetaData` helper                                                                           | `ContextKTX.kt`                                                                                                                                           |
| QR bitmap                      | `Bitmap.Config.ARGB_4444`                              | `Bitmap.Config.ARGB_8888`                                                                                     | `QrCodeUtil.kt`                                                                                                                                           |
| Wi-Fi P2P state                | `NetworkInfo` / `isConnected`                          | `WifiP2pManager.requestConnectionInfo`                                                                        | `WlanP2pBroadCastReceiver.kt`, `WlanP2pController.kt`                                                                                                     |
| Location                       | `Criteria`, `getBestProvider`                          | `getProviders(true)` + `getLastKnownLocation`                                                                 | `LocationService.kt`                                                                                                                                      |
| Media3 session                 | `AcceptedResultBuilder(session)`                       | `AcceptedResultBuilder(session, controller)`                                                                  | `MediaPlayback101Service.kt`                                                                                                                              |
| Overlay window                 | `TYPE_PHONE`, `FLAG_LAYOUT_INSET_DECOR`                | `TYPE_APPLICATION_OVERLAY`, removed deprecated flag                                                           | `FloatWindowHome.kt`                                                                                                                                      |
| CameraX resolution             | `Preview.Builder.setTargetResolution(Size)`            | `ResolutionSelector` + `ResolutionStrategy`                                                                   | `CameraStreamManager.kt`                                                                                                                                  |
| Display metrics                | `Display.getRealMetrics` / `defaultDisplay`            | `WindowManager.maximumWindowMetrics` on API 30+, resource metrics fallback                                    | `ScreenStreamManager.kt`, `ScreenCaptureService.kt`                                                                                                       |
| Bluetooth GATT                 | Deprecated `connectGatt` overloads                     | `BluetoothGattConnectionSettings` on API 37+, transport overload fallback                                     | `BluetoothController.kt`                                                                                                                                  |

## Build-tooling deprecation: migrated

The `org.jetbrains.kotlin.android` plugin is no longer required with AGP 9.
The project now uses AGP 9.5's built-in Kotlin support.

Completed steps:

1. Removed `android.builtInKotlin=false` from `gradle.properties`.
2. Removed `android.newDsl=false` so the AGP 9 DSL is used by default.
3. Removed `alias(libs.plugins.kotlin.android)` from the root build and all Android modules.
4. Removed the now-unused `kotlin-android` plugin alias from the version catalog.
5. Kept the Kotlin Compose, Parcelize and KSP plugins.
6. Verified all application and library modules.

This removed the previous warnings for approximately 15 Android modules.

## Non-deprecation warnings: migrated

The previous 42 code-quality warnings were also resolved:

| Category                              | Fix                                                                                                             |
|---------------------------------------|-----------------------------------------------------------------------------------------------------------------|
| Parcelize properties                  | Added `@IgnoredOnParcel` to computed/transient fields                                                           |
| Raw `Object` locks                    | Replaced manual monitor locks with `ReentrantLock` + `Condition`                                                |
| Unchecked generic casts               | Removed where possible; scoped `@Suppress("UNCHECKED_CAST")` with comments for reflection/dynamic class loading |
| Unsafe list casts                     | Replaced with `List<*>` + `filterIsInstance`                                                                    |
| Redundant safe calls/casts/conditions | Removed redundant Kotlin code                                                                                   |
| Room schema export                    | Added `room.schemaLocation` KSP argument; schema generated under `appsets/schemas`                              |
| Kotlin 2.6 intersection inference     | Added explicit `arrayOf<Any>` type argument                                                                     |
| Raw Java classes in Kotlin            | Replaced `Object`/`Integer` with Kotlin `Any`/`Int` equivalents                                                 |
| Bluetooth/Wlan warnings               | Removed deprecated safe calls and redundant conversions                                                         |

The final forced-recompile scan reports **0 Kotlin/Java compiler warnings** for
the app and all auxiliary modules.

## Status

- Deprecated app APIs: **0 remaining**
- Deprecated build plugin configuration: **0 remaining**
- Compiler warnings: **0 remaining**
- Room schema: exported to `appsets/schemas`

## Verification

```text
:appsets:compileDevDebugKotlin        BUILD SUCCESSFUL
:app:assembleDevDebug                 BUILD SUCCESSFUL
:app:assembleFullDebug                BUILD SUCCESSFUL
:share:testDebugUnitTest              BUILD SUCCESSFUL (7 tests, 0 failures)
:proxy:assembleDebug                  BUILD SUCCESSFUL
:launcher:assembleDebug               BUILD SUCCESSFUL
:share:assembleDebug                  BUILD SUCCESSFUL
:connect:bluetooth:assembleDebug      BUILD SUCCESSFUL
:connect:wlan:assembleDebug           BUILD SUCCESSFUL
:screen_share:assembleDebug           BUILD SUCCESSFUL
:bard:assembleDebug                   BUILD SUCCESSFUL
:view_system:assembleDevDebug         BUILD SUCCESSFUL
:webserver:assembleDebug              BUILD SUCCESSFUL
:baselineprofile:compileNonMinifiedReleaseKotlin  BUILD SUCCESSFUL
```

The build now uses AGP 9.5's built-in Kotlin compiler. The Kotlin Android
plugin warning is no longer emitted during configuration.
