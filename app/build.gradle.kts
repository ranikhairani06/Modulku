plugins {
    alias(libs.plugins.android.application)
}

android {
    namespace = "com.example.modulku"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.example.modulku"
        minSdk = 24
        targetSdk = 35
        versionCode = 4
        versionName = "1.3"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    signingConfigs {
        getByName("debug") {
            enableV1Signing = true
            enableV2Signing = true
            enableV3Signing = true
        }
    }

    buildTypes {
        release {
            optimization {
                enable = false
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
}

dependencies {
    implementation(libs.androidx.activity.ktx)
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.constraintlayout)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.recyclerview)
    implementation(libs.androidx.media3.exoplayer)
    implementation(libs.androidx.media3.ui)
    implementation(libs.material)
    // Retrofit untuk komunikasi dengan API
    implementation("com.squareup.retrofit2:retrofit:2.11.0")

// Gson untuk mengubah JSON menjadi objek Kotlin
    implementation("com.squareup.retrofit2:converter-gson:2.11.0")

// OkHttp untuk HTTP client dan logging
    implementation("com.squareup.okhttp3:logging-interceptor:4.12.0")
    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
}