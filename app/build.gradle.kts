plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "com.guiatreino.app"
    compileSdk = 35

    defaultConfig {
        // Identificador novo: instala ao lado do app antigo
        applicationId = "com.guiatreino.app"
        minSdk = 26
        targetSdk = 35
        versionCode = 7
        versionName = "1.6"

        // Só processadores de celular (deixa o APK menor)
        ndk {
            abiFilters += listOf("arm64-v8a", "armeabi-v7a")
        }
    }

    // Chave fixa: cada APK novo instala por cima do anterior sem apagar as fotos
    signingConfigs {
        getByName("debug") {
            storeFile = file("debug.keystore")
            storePassword = "android"
            keyAlias = "androiddebugkey"
            keyPassword = "android"
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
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
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.12.01")
    implementation(composeBom)

    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("androidx.navigation:navigation-compose:2.8.5")

    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")

    // Fotos
    implementation("io.coil-kt:coil-compose:2.7.0")

    // Leitura de texto de prints, fotos e PDFs (no próprio celular)
    implementation("com.google.mlkit:text-recognition:16.0.1")

    // Recorte de fotos (livre, proporções e girar)
    implementation("com.vanniktech:android-image-cropper:4.6.0")
}
