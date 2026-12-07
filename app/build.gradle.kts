import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

// `-Pemulator` adds x86_64 libraries so the app also runs on the PC's emulator (never ship it).
// `-Pstandin` = the same, plus no sprite frames: Capri is the code-drawn stand-in ([StandIn]).
val standin = project.hasProperty("standin")
val emulator = standin || project.hasProperty("emulator")

// 8.2: the release signing key. keystore.properties (git-ignored) says where your key is and holds its password;
// without it, release builds come out unsigned. Never commit the key or that file.
val keyProps = Properties().apply {
    val f = rootProject.file("keystore.properties")
    if (f.exists()) f.reader(Charsets.UTF_8).use { load(it) }
}
val hasKey = !keyProps.getProperty("storePassword").isNullOrBlank() &&
    keyProps.getProperty("storePassword") != "TYPE_YOUR_PASSWORD_HERE"

android {
    namespace = "io.github.kurtking514_byte.capricorn"
    compileSdk = 35

    defaultConfig {
        applicationId = "io.github.kurtking514_byte.capricorn"
        minSdk = 28
        targetSdk = 35
        versionCode = 3
        versionName = "0.2.1"
        // 6.1: Vosk's native libraries only for real phones (drops the x86 emulator ones, ~half the size)
        ndk { abiFilters += listOf("arm64-v8a", "armeabi-v7a") + (if (emulator) listOf("x86_64") else emptyList()) }
    }

    // 7.1: the AI library's 32-bit copy (19 MB) is left out: its 0.5B model can't run on 32-bit phones anyway
    packaging { jniLibs { excludes += "**/armeabi-v7a/libllm_inference_engine_jni.so" } }

    signingConfigs {
        if (hasKey) create("release") {
            storeFile = file(keyProps.getProperty("storeFile"))
            storePassword = keyProps.getProperty("storePassword")
            keyAlias = keyProps.getProperty("keyAlias", "capri")
            keyPassword = keyProps.getProperty("keyPassword", keyProps.getProperty("storePassword"))
        }
    }

    buildTypes {
        release {
            if (hasKey) signingConfig = signingConfigs.getByName("release")
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }
    // the only app assets are her sprite frames (app/src/main/assets/skin/); -Pstandin leaves them out
    if (standin) sourceSets.getByName("main").assets.setSrcDirs(emptyList<String>())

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
