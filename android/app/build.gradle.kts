plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

val vCode = (System.getenv("VERSION_CODE") ?: "1").toInt()
val webUrl = System.getenv("WEB_URL") ?: ""
val ghRepo = System.getenv("GH_REPO") ?: ""
val ksFile = System.getenv("KEYSTORE_FILE")

android {
    namespace = "com.riwafex.insite"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.riwafex.insite"
        minSdk = 29
        targetSdk = 34
        versionCode = vCode
        versionName = "1.0.$vCode"
        buildConfigField("String", "WEB_URL", "\"$webUrl\"")
        buildConfigField("String", "GH_REPO", "\"$ghRepo\"")
    }

    signingConfigs {
        create("release") {
            if (ksFile != null) {
                storeFile = file(ksFile)
                storePassword = System.getenv("KEYSTORE_PASSWORD")
                keyAlias = System.getenv("KEY_ALIAS")
                keyPassword = System.getenv("KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = if (ksFile != null) signingConfigs.getByName("release") else signingConfigs.getByName("debug")
        }
    }

    buildFeatures { buildConfig = true }

    lint {
        checkReleaseBuilds = false
        abortOnError = false
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}

dependencies {
    implementation("androidx.appcompat:appcompat:1.7.0")
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.activity:activity-ktx:1.9.1")
    implementation("androidx.webkit:webkit:1.11.0")
}
