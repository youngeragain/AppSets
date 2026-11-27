data class DesignProjectInfo(val name: String, val enable: Boolean = true, val isLib: Boolean = true) {
    companion object Companion {

        fun get(name: String): DesignProjectInfo? {
            return all().firstOrNull { it.name == name }
        }

        fun all(): List<DesignProjectInfo> {
            return listOf<DesignProjectInfo>(
                DesignProjectInfo(":app", enable = true, isLib = false),
                DesignProjectInfo(":starter", enable = true),
                DesignProjectInfo(":appsets", enable = true),
                DesignProjectInfo(":music", enable = true),
                DesignProjectInfo(":io", enable = true),
                DesignProjectInfo(":compose_share", enable = true),
                DesignProjectInfo(":launcher", enable = true),
                DesignProjectInfo(":webserver", enable = true),
                DesignProjectInfo(":share", enable = true),
                DesignProjectInfo(":proxy", enable = true),
                DesignProjectInfo(":baselineprofile", enable = true),
                DesignProjectInfo(":compose_addons", enable = false),
                DesignProjectInfo(":binder", enable = false),
                DesignProjectInfo(":purple_native", enable = false),
                DesignProjectInfo(":webrtc", enable = false),
                DesignProjectInfo(":screen_share", enable = true),
                DesignProjectInfo(":app_multiplatform", enable = false, isLib = true),
                DesignProjectInfo(":bard", enable = true, isLib = false),
                DesignProjectInfo(":connect:bluetooth", enable = true, isLib = false),
                DesignProjectInfo(":connect:wlan", enable = true, isLib = false),
                DesignProjectInfo(":view_system", enable = true, isLib = false),
            )
        }

        fun isLib(projectName: String): Boolean {
            val projectInfo = all().firstOrNull { it.name == projectName }
            if (projectInfo == null) {
                return false
            }
            return projectInfo.isLib
        }
    }
}

enableFeaturePreview("TYPESAFE_PROJECT_ACCESSORS")

pluginManagement {

    /**
     * The pluginManagement.repositories block configures the
     * repositories Gradle uses to search or download the Gradle plugins and
     * their transitive dependencies. Gradle pre-configures support for remote
     * repositories such as JCenter, Maven Central, and Ivy. You can also use
     * local repositories or define your own remote repositories. Here we
     * define the Gradle Plugin Portal, Google's Maven repository,
     * and the Maven Central Repository as the repositories Gradle should use to look for its
     * dependencies.
     */

    repositories {
        maven { url = uri("https://maven.aliyun.com/repository/google") }
        maven { url = uri("https://maven.aliyun.com/repository/public") }
        maven { url = uri("https://maven.aliyun.com/repository/gradle-plugin") }
        gradlePluginPortal()
        google()
        mavenCentral()
        maven {
            url = uri("https://repo1.maven.org/maven2/")
        }
        maven {
            url = uri("https://jitpack.io")
        }
        maven {
            url = uri("https://storage.googleapis.com/r8-releases/raw")
        }
        maven {
            name = "Google"
            url = uri("https://maven.google.com/")
        }
        maven {
            url = uri("https://plugins.gradle.org/m2/")
        }
        /*maven {
            name = "MavenLocal"
            url = uri("file://D:/MavenLocal")
        }*/
    }
}

dependencyResolutionManagement {

    /**
     * The dependencyResolutionManagement.repositories
     * block is where you configure the repositories and dependencies used by
     * all modules in your project, such as libraries that you are using to
     * create your application. However, you should configure module-specific
     * dependencies in each module-level build.gradle file. For new projects,
     * Android Studio includes Google's Maven repository and the Maven Central
     * Repository by default, but it does not configure any dependencies (unless
     * you select a template that requires some).
     */

    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        maven { url = uri("https://maven.aliyun.com/repository/google") }
        maven { url = uri("https://maven.aliyun.com/repository/public") }
        maven { url = uri("https://maven.aliyun.com/repository/gradle-plugin") }
        google()
        mavenCentral()
        maven {
            url = uri("https://repo1.maven.org/maven2/")
        }
        maven {
            url = uri("https://jitpack.io")
        }
        maven {
            url = uri("https://storage.googleapis.com/r8-releases/raw")
        }
        maven {
            name = "Google"
            url = uri("https://maven.google.com/")
        }
        maven {
            url = uri("https://plugins.gradle.org/m2/")
        }
        maven {
            url = uri("https://jcenter.bintray.com/")
        }
        /*maven {
            name = "MavenLocal"
            url = uri("file://D:/MavenLocal")
        }*/
    }
}

plugins {
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
}

rootProject.name = "AppSets-Android"

DesignProjectInfo.all().forEach { projectInfo ->
    if (projectInfo.enable) {
        include(projectInfo.name)
    }
}