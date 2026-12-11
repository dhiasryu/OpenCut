plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "id.iasryu.editor"
    compileSdk = 36
    defaultConfig {
        applicationId = "id.iasryu.editor"
        minSdk = 29
        targetSdk = 36
        versionCode = 76
        versionName = "0.26.26"
        ndk { abiFilters += "arm64-v8a" }
    }
    // Kunci tetap dibaca dari environment; tanpa itu memakai kunci debug biasa.
    val keystore = System.getenv("KEYSTORE_FILE")
    if (!keystore.isNullOrBlank()) {
        signingConfigs.getByName("debug") {
            storeFile = file(keystore)
            storePassword = System.getenv("KEYSTORE_PASSWORD")
            keyAlias = "iasmotion"
            keyPassword = System.getenv("KEYSTORE_PASSWORD")
        }
    }
    // Versi rilis dioptimalkan (jauh lebih ringan daripada debug), ditandatangani kunci yang sama.
    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
            signingConfig = signingConfigs.getByName("debug")
        }
    }
    buildFeatures { compose = true }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

kotlin { jvmToolchain(17) }

dependencies {
    val media3 = "1.11.1"
    implementation(platform("androidx.compose:compose-bom:2025.09.00"))
    implementation("androidx.compose.material3:material3")
    implementation("androidx.activity:activity-compose:1.11.0")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.9.4")
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20240303")
    implementation("androidx.media3:media3-exoplayer:$media3")
    implementation("androidx.media3:media3-ui:$media3")
    implementation("androidx.media3:media3-transformer:$media3")
    implementation("androidx.media3:media3-effect:$media3")
    implementation("androidx.media3:media3-common:$media3")
}
