import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

val localProps = Properties().apply {
    val f = rootProject.file("local.properties")
    if (f.exists()) f.inputStream().use { load(it) }
}
android {
    namespace = "com.sona.assistant"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.sona.assistant"
        minSdk = 26
        targetSdk = 36
        versionCode = 1
        versionName = "0.1.0"

        // No API key is committed to the repo. Optional private keys come from local.properties.
        buildConfigField("String", "ARK_MODEL", "\"dola-seed-2-1-turbo-260628\"")
        fun prop(name: String): String =
            (localProps.getProperty(name) ?: "").trim().replace("\\", "\\\\").replace("\"", "\\\"")
        buildConfigField("String", "DEFAULT_GEMINI_KEY", "\"" + prop("SONA_GEMINI_KEY") + "\"")
        buildConfigField("String", "DEFAULT_BYTEPLUS_KEY", "\"" + prop("SONA_ARK_KEY") + "\"")

        // The sherpa-onnx wake word library ships four ABIs. Phones use arm64-v8a or
        // armeabi-v7a, so the other two are left out to keep the APK smaller.
        ndk {
            abiFilters += listOf("arm64-v8a", "armeabi-v7a")
        }
    }

    // Two product flavors. Both include the optional AccessibilityService screen agent,
    // so both can tap the End call button when Telecom blocks a hang up.
    flavorDimensions += "edition"
    productFlavors {
        create("play") {
            dimension = "edition"
            buildConfigField("boolean", "SCREEN_CONTROL", "true")
        }
        create("direct") {
            dimension = "edition"
            buildConfigField("boolean", "SCREEN_CONTROL", "true")
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            val storeFile = localProps.getProperty("SONA_STORE_FILE") ?: ""
            val storePassword = localProps.getProperty("SONA_STORE_PASSWORD") ?: ""
            val keyAlias = localProps.getProperty("SONA_KEY_ALIAS") ?: ""
            val keyPassword = localProps.getProperty("SONA_KEY_PASSWORD") ?: ""
            if (storeFile.isNotBlank()) {
                signingConfig = signingConfigs.create("release") {
                    this.storeFile = rootProject.file(storeFile)
                    this.storePassword = storePassword
                    this.keyAlias = keyAlias
                    this.keyPassword = keyPassword
                }
            }
        }
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    testOptions {
        // Lets pure-JVM tests use Android classes with default return values.
        unitTests.isReturnDefaultValues = true
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.activity:activity-compose:1.8.2")
    implementation(platform("androidx.compose:compose-bom:2024.09.00"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")

    // On-device wake word (Phase 2). The AAR has ONNX Runtime linked inside.
    implementation(files("libs/sherpa-onnx.aar"))

    testImplementation("junit:junit:4.13.2")
}

