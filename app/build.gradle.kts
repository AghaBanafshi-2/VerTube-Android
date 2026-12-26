plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

val ciKeystorePath = System.getenv("ANDROID_KEYSTORE_PATH")
val ciSigningEnabled = !ciKeystorePath.isNullOrBlank()

android {
    namespace = "com.aghabanafshi.vertube"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.aghabanafshi.vertube"
        minSdk = 23
        targetSdk = 35
        versionCode = 1
        versionName = "1.0.0"
        buildConfigField("String", "VER_TUBE_URL", "\"https://dl-360.s3-website.ir-central1.arvanstorage.ir/\"")
    }

    buildFeatures {
        buildConfig = true
    }

    signingConfigs {
        if (ciSigningEnabled) {
            create("ci") {
                storeFile = file(ciKeystorePath!!)
                storePassword = System.getenv("ANDROID_KEYSTORE_PASSWORD")
                keyAlias = System.getenv("ANDROID_KEY_ALIAS")
                keyPassword = System.getenv("ANDROID_KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        debug {
            if (ciSigningEnabled) {
                signingConfig = signingConfigs.getByName("ci")
            }
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
            isDebuggable = true
        }
        release {
            if (ciSigningEnabled) {
                signingConfig = signingConfigs.getByName("ci")
            }
            isMinifyEnabled = false
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
}
