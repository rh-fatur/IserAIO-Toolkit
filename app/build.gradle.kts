plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.hsr.isertoolkit"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.hsr.isertoolkit"
        minSdk = 31
        targetSdk = 34
        versionCode = 2
        versionName = "2.0"
    }

    // standard : APK biasa, bisa dipasang di perangkat mana pun (fitur sistem lewat adb grant / root).
    // system   : memakai sharedUserId android.uid.system, untuk ditanam di ROM (ditandatangani kunci platform).
    flavorDimensions += "dist"
    productFlavors {
        create("standard") { dimension = "dist" }
        create("system") {
            dimension = "dist"
            versionNameSuffix = "-system"
        }
    }

    // Tanda tangan rilis: dari env (CI/secrets) bila ada, jika tidak memakai debug key.
    val ciKeystore: String? = System.getenv("KEYSTORE_PATH")
    signingConfigs {
        if (ciKeystore != null) {
            create("ci") {
                storeFile = file(ciKeystore)
                storePassword = System.getenv("KEYSTORE_PASSWORD")
                keyAlias = System.getenv("KEY_ALIAS")
                keyPassword = System.getenv("KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = signingConfigs.getByName(if (ciKeystore != null) "ci" else "debug")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions { jvmTarget = "17" }

    buildFeatures { compose = true }
    // Compose compiler 1.5.8 <-> Kotlin 1.9.22 (sama dengan KitchenDroid yang terbukti build)
    composeOptions { kotlinCompilerExtensionVersion = "1.5.8" }

    lint {
        abortOnError = false
        disable += "ProtectedPermissions"
    }

    packaging {
        resources { excludes += "/META-INF/{AL2.0,LGPL2.1}" }
    }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2024.02.00"))
    implementation("androidx.core:core-ktx:1.12.0")
    implementation("androidx.activity:activity-compose:1.8.2")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.7.0")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.7.0")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.7.3")
}
