plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("com.google.gms.google-services")   // needs app/google-services.json (see README)
}

android {
    namespace = "com.camshield.app"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.camshield.app"
        minSdk = 28          // Android 9+ (tested on Samsung Galaxy S8+, Android 9)
        targetSdk = 35
        versionCode = 2
        versionName = "0.2"
    }

    buildTypes {
        release {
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

dependencies {
    // Firebase: zones, devices, events, pairing codes
    implementation(platform("com.google.firebase:firebase-bom:33.5.1"))
    implementation("com.google.firebase:firebase-firestore")
    implementation("com.google.firebase:firebase-auth")

    // Location updates
    implementation("com.google.android.gms:play-services-location:21.3.0")

    // Unit tests (app/src/test)
    testImplementation("junit:junit:4.13.2")
}
