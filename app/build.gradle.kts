plugins {
    id("com.android.application")
}

android {
    namespace = "com.doubao.arksim"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.doubao.arksim"
        minSdk = 24
        targetSdk = 35
        versionCode = 300
        versionName = "3.0.0"
    }

    signingConfigs {
        create("release") {
            // 沿用旧壳 APK 的 debug 签名，保证老用户可以直接覆盖安装并保留本地数据。
            // 如果你不需要覆盖旧版，请换成自己的 release keystore 或删除此段改用 debug 签名。
            storeFile = rootProject.file("keystore/debug.keystore")
            storePassword = "android"
            keyAlias = "androiddebugkey"
            keyPassword = "android"
        }
    }

    buildTypes {
        getByName("release") {
            isMinifyEnabled = false
            isShrinkResources = false
            signingConfig = signingConfigs.getByName("release")
        }
        getByName("debug") {
            isMinifyEnabled = false
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}
