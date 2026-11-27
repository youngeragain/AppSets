//noinspection WrongGradleMethod
import com.android.build.api.dsl.ApplicationExtension
import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.androidx.baselineprofile)
    alias(libs.plugins.google.ksp)
}

// apply(from = "custom_build.gradle")


configure<ApplicationExtension> {
    namespace = "xcj.app.container"
    compileSdk = libs.versions.android.compileSdk.get().toInt()
    compileSdkMinor = libs.versions.android.compileSdkMinor.get().toInt()

    signingConfigs {
        getKeystoreProperties()?.let { props ->
            create("release") {
                keyAlias = props.getProperty("keyAlias")
                keyPassword = props.getProperty("keyPassword")
                storeFile = file(props.getProperty("storeFile"))
                storePassword = props.getProperty("storePassword")
            }
        }
    }

    defaultConfig {
        applicationId = "xcj.app.container"
        minSdk = libs.versions.android.minSdk.get().toInt()
        targetSdk = libs.versions.android.targetSdk.get().toInt()
        versionCode = libs.versions.app.appsets.versionCode.get().toInt()
        versionName = libs.versions.app.appsets.versionName.get()

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        ndk {
            abiFilters += "arm64-v8a"
        }

        // The product ships English and Simplified Chinese resources only.
        resourceConfigurations += listOf("en", "zh")
    }

    buildTypes {
        release {
            isShrinkResources = true
            isMinifyEnabled = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            signingConfig = signingConfigs.findByName("release")
        }
        debug {
            isShrinkResources = false
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
        create("benchmark") {
            initWith(getByName("release"))
            signingConfig = signingConfigs.getByName("debug")
            isDebuggable = false
            isMinifyEnabled = false
            isShrinkResources = false
            matchingFallbacks += listOf("release")
        }
    }

    flavorDimensions += "version"
    productFlavors {
        create("dev") {
            dimension = "version"
            applicationIdSuffix = ".dev"
            versionNameSuffix = "-dev"
        }
        create("full") {
            dimension = "version"
        }
    }

    buildFeatures {
        compose = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }

    androidResources {
        ignoreAssetsPatterns += "PublicSuffixDatabase.list"
    }

    packaging {
        resources {
            excludes += listOf(
                "/META-INF/INDEX.LIST",
                "/META-INF/io.netty.versions.properties",
                "/META-INF/{AL2.0,LGPL2.1}",
                "/META-INF/*.version",
                "/META-INF/*.textproto",
                "/META-INF/*.kotlin_module",
                "/META-INF/com/android/build/grale/*.properties",
                "/*.json",
                "/*.properties",
                "/META-INF/native/**",
                "/META-INF/native-image/**",
                "/META-INF/**/LICENSE*",
                "/META-INF/**/NOTICE*",
                "/META-INF/LICENSE*",
                "/META-INF/NOTICE*",
                "/META-INF/DEPENDENCIES",
                "/META-INF/*.md",
                "**/PublicSuffixDatabase.list"
            )
        }
    }
}

dependencies {
    implementation(project(":starter"))
    implementation(project(":io"))
    implementation(project(":appsets"))
    implementation(project(":music"))
    implementation(project(":compose_share"))
    implementation(project(":launcher"))
    implementation(project(":share"))
    implementation(project(":proxy"))

    // Baseline profile generator module
    baselineProfile(project(":baselineprofile"))
    implementation(libs.androidx.profileinstaller)

    // Watches debug builds for leaked Activities/Fragments/Views and reports them.
    debugImplementation(libs.leakcanary.android)
}


fun getKeystoreProperties(): Properties? {
    val keystorePropertiesFile = rootProject.file("keystore.properties")
    if (keystorePropertiesFile.exists()) {
        val keystoreProperties = Properties()
        keystoreProperties.load(keystorePropertiesFile.inputStream())
        return keystoreProperties
    }
    return null
}