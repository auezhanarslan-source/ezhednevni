plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "kz.arslan.planner"
    compileSdk = 34

    defaultConfig {
        applicationId = "kz.arslan.planner"
        minSdk = 26          // Android 8.0 и новее
        targetSdk = 34
        versionCode = 7      // увеличивай при каждом обновлении
        versionName = "4.2"
    }

    // Постоянный ключ подписи: благодаря ему новые версии ставятся поверх старых
    signingConfigs {
        create("own") {
            storeFile = file("planner.keystore")
            storePassword = "planner123"
            keyAlias = "planner"
            keyPassword = "planner123"
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName("own")
        }
        debug {
            signingConfig = signingConfigs.getByName("own")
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
        compose = true
    }
    composeOptions {
        kotlinCompilerExtensionVersion = "1.5.14"
    }
    lint {
        checkReleaseBuilds = false
        abortOnError = false
    }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2024.06.00"))
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.activity:activity-compose:1.9.0")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-core")
}
