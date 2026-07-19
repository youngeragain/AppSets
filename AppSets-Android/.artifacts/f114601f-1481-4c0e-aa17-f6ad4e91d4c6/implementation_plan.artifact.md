# 适配 AGP 9.0+ 内置 Kotlin 支持计划

为了解决构建过程中的 `Deprecated 'org.jetbrains.kotlin.android' plugin usage` 警告，并适配 AGP 9.0+ 的新特性，我们需要将项目迁移到 AGP 内置的 Kotlin 支持。

## 用户评审要求

> [!IMPORTANT]
> 1. **内置 Kotlin 支持**: 从 AGP 9.0 开始，Android Gradle Plugin 可以直接处理 Kotlin 编译，不再强制要求显式应用 `org.jetbrains.kotlin.android` 插件。
> 2. **环境变量清理**: 必须从 `gradle.properties` 中移除旧的实验性标志。

## 拟议变更

### 1. 全局配置清理
#### [MODIFY] [gradle.properties](file:///C:/Users/12248/Documents/Github/AppSets/AppSets-Android/gradle.properties)
- 移除 `android.builtInKotlin=false` (或 `true`)。
- 移除 `android.newDsl=false` (或 `true`)。

### 2. 模块级插件更新
在所有 Android 模块（Application 和 Library）中：
#### [MODIFY] `build.gradle.kts` (各模块)
- 移除 `alias(libs.plugins.kotlin.android)`。
- 保留 `libs.plugins.kotlin.compose` 和 `libs.plugins.google.ksp`（如果存在），因为它们目前仍作为独立功能或插件存在。

### 3. 根目录配置更新
#### [MODIFY] [build.gradle.kts](file:///C:/Users/12248/Documents/Github/AppSets/AppSets-Android/build.gradle.kts)
- 移除 `alias(libs.plugins.kotlin.android) apply false`。

## 验证计划

### 自动化验证
- 执行 `./gradlew clean` 确保缓存清理。
- 执行 `./gradlew assembleDebug` 验证构建是否成功。

### 预期结果
- 构建成功。
- 不再出现 `Deprecated 'org.jetbrains.kotlin.android' plugin usage` 警告。

> [!NOTE]
> 之前的构建失败显示了网络连接问题 (`Connection refused: getsockopt` to `127.0.0.1:7890`)。这通常是因为本地代理配置不当或代理未启动。请确保您的网络连接正常或正确配置 Gradle 代理。
