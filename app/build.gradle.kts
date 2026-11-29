plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "io.github.kurtking514_byte.capricorn"
    compileSdk = 35

    defaultConfig {
        applicationId = "io.github.kurtking514_byte.capricorn"
        minSdk = 28
        targetSdk = 35
        versionCode = 1
        versionName = "0.1.0"
        // 6.1: Vosk's native libraries only for real phones (drops the x86 emulator ones, ~half the size)
        ndk { abiFilters += listOf("arm64-v8a", "armeabi-v7a") }
    }

    // 7.1: the AI library's 32-bit copy (19 MB) is left out: its 0.5B model can't run on 32-bit phones anyway
    packaging { jniLibs { excludes += "**/armeabi-v7a/libllm_inference_engine_jni.so" } }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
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
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.ui)
    implementation(libs.androidx.ui.graphics)
    implementation(libs.androidx.ui.tooling.preview)
    implementation(libs.androidx.material3)
    debugImplementation(libs.androidx.ui.tooling)
    // 6.1: offline speech recognition (the model is downloaded on request, not bundled)
    implementation("com.alphacephei:vosk-android:0.3.75")
    implementation("net.java.dev.jna:jna:5.18.1@aar")
    implementation("com.google.mediapipe:tasks-genai:0.10.35")          // 7.1: her offline brain (LLM Inference)
}
