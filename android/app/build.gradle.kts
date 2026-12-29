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

val googleWebClientId = (
    localProps.getProperty("GOOGLE_WEB_CLIENT_ID")
        ?: System.getenv("GOOGLE_WEB_CLIENT_ID")?.takeIf { it.isNotBlank() }
        ?: "95805617611-fl2f05jo53booki17tnma8v74hf09v22.apps.googleusercontent.com"
).replace("\"", "\\\"")

val keystorePath = (
    localProps.getProperty("ANDROID_KEYSTORE_PATH")
        ?: System.getenv("ANDROID_KEYSTORE_PATH")
)?.takeIf { it.isNotBlank() }
val keystorePassword = (
    localProps.getProperty("ANDROID_KEYSTORE_PASSWORD")
        ?: System.getenv("ANDROID_KEYSTORE_PASSWORD")
)?.takeIf { it.isNotBlank() }
val keyAliasValue = (
    localProps.getProperty("ANDROID_KEY_ALIAS")
        ?: System.getenv("ANDROID_KEY_ALIAS")
)?.takeIf { it.isNotBlank() }
val keyPasswordValue = (
    localProps.getProperty("ANDROID_KEY_PASSWORD")
        ?: System.getenv("ANDROID_KEY_PASSWORD")
)?.takeIf { it.isNotBlank() }
val hasReleaseSigning = keystorePath != null &&
    file(keystorePath).exists() &&
    keystorePassword != null &&
    keyAliasValue != null &&
    keyPasswordValue != null

android {
    namespace = "com.nexusai.app"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.nexusai.app"
        minSdk = 24
        targetSdk = 35
        versionCode = 12
        versionName = "3.10.0"

        buildConfigField("String", "API_BASE_URL", "\"https://nexus-ai-c4e2.onrender.com\"")
        buildConfigField("String", "FIREBASE_API_KEY", "\"AIzaSyC9L-G7qBfr6IXsfdT5L8IVCOvZMIA4x4w\"")
        buildConfigField("String", "FIREBASE_PROJECT_ID", "\"workflow-709b0\"")
        buildConfigField("String", "GOOGLE_WEB_CLIENT_ID", "\"$googleWebClientId\"")

        vectorDrawables {
            useSupportLibrary = true
        }
    }

    signingConfigs {
        if (hasReleaseSigning) {
            create("release") {
                storeFile = file(keystorePath!!)
                storePassword = keystorePassword
                keyAlias = keyAliasValue
                keyPassword = keyPasswordValue
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            if (hasReleaseSigning) {
                signingConfig = signingConfigs.getByName("release")
            }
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
        buildConfig = true
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
            excludes += "/META-INF/DEPENDENCIES"
        }
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.10.01")
    implementation(composeBom)
    androidTestImplementation(composeBom)

    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.6")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.6")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.6")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.browser:browser:1.8.0")

    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")

    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("io.coil-kt:coil-compose:2.7.0")
    implementation("com.tom-roush:pdfbox-android:2.0.27.0")

    // Native Google Sign-In via Android Credential Manager (used when GOOGLE_WEB_CLIENT_ID is set)
    implementation("androidx.credentials:credentials:1.3.0")
    implementation("androidx.credentials:credentials-play-services-auth:1.3.0")
    implementation("com.google.android.libraries.identity.googleid:googleid:1.1.1")

    debugImplementation("androidx.compose.ui:ui-tooling")
}
