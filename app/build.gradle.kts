import java.io.File
import java.util.Locale

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

// CI truyền -PversionCode=$GITHUB_RUN_NUMBER -PversionName=x.y
val appVersionCode = (project.findProperty("versionCode") as String?)?.toIntOrNull() ?: 1
val appVersionName = (project.findProperty("versionName") as String?) ?: ("1.0." + appVersionCode)
// Repo GitHub dùng cho tính năng tự cập nhật (CI truyền $GITHUB_REPOSITORY)
val updateRepo = (project.findProperty("updateRepo") as String?) ?: "example/dasuco"

android {
    namespace = "com.daisuco.co"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.daisuco.co"
        minSdk = 24
        targetSdk = 35
        versionCode = appVersionCode
        versionName = appVersionName
        buildConfigField("String", "UPDATE_REPO", "\"$updateRepo\"")
    }

    signingConfigs {
        create("release") {
            val ks = rootProject.file("keystore/dasuco.jks")
            if (ks.exists()) {
                storeFile = ks
                storePassword = System.getenv("KS_PASS") ?: "dasuco2026"
                keyAlias = "dasuco"
                keyPassword = System.getenv("KS_PASS") ?: "dasuco2026"
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            if (rootProject.file("keystore/dasuco.jks").exists()) {
                signingConfig = signingConfigs.getByName("release")
            }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
    buildFeatures {
        buildConfig = true
    }
    lint {
        checkReleaseBuilds = false
    }
    packaging {
        resources.excludes += setOf("META-INF/*.kotlin_module")
    }
}

dependencies {
    testImplementation("junit:junit:4.13.2")
}

// Tên file APK cố định để tính năng update trong app tìm được
tasks.matching { it.name.contains("packageRelease") || it.name.contains("packageDebug") }.configureEach {
    notCompatibleWithConfigurationCache("apk rename")
}

afterEvaluate {
    val renameTask = tasks.register("renameReleaseApk") {
        doLast {
            val outDir = file("build/outputs/apk/release")
            val f = outDir.listFiles()?.firstOrNull { it.name.endsWith(".apk") }
            if (f != null && !f.name.equals("DaSuCo-latest.apk", ignoreCase = true)) {
                val target = File(outDir, "DaSuCo-latest.apk")
                if (!f.renameTo(target)) logger.lifecycle("rename apk failed")
                logger.lifecycle("APK: ${target.absolutePath}")
            }
        }
    }
    tasks.matching { it.name == "assembleRelease" }.configureEach {
        finalizedBy(renameTask)
    }
}
