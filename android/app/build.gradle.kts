import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

if (file("google-services.json").exists()) {
    apply(plugin = "com.google.gms.google-services")
}

val localProps = Properties().apply {
    val file = rootProject.file("local.properties")
    if (file.exists()) {
        file.inputStream().use { load(it) }
    }
}

val apiBaseUrl: String = (
    localProps.getProperty("API_BASE_URL")
        ?: System.getenv("API_BASE_URL")
        ?: "http://10.0.2.2:8080"
    ).trim().trimEnd('/')

val keystorePathProp: String? = (
    localProps.getProperty("OPENWORD_KEYSTORE_PATH")
        ?: System.getenv("OPENWORD_KEYSTORE_PATH")
    )?.trim()?.takeIf { it.isNotBlank() }
val keystorePasswordProp: String? = (
    localProps.getProperty("OPENWORD_KEYSTORE_PASSWORD")
        ?: System.getenv("OPENWORD_KEYSTORE_PASSWORD")
    )?.trim()?.takeIf { it.isNotBlank() }
val keyAliasProp: String? = (
    localProps.getProperty("OPENWORD_KEY_ALIAS")
        ?: System.getenv("OPENWORD_KEY_ALIAS")
    )?.trim()?.takeIf { it.isNotBlank() }
val keyPasswordProp: String? = (
    localProps.getProperty("OPENWORD_KEY_PASSWORD")
        ?: System.getenv("OPENWORD_KEY_PASSWORD")
    )?.trim()?.takeIf { it.isNotBlank() }
val resolvedKeystoreFile = keystorePathProp?.let { path ->
    val direct = file(path)
    if (direct.exists()) direct else rootProject.file(path)
}?.takeIf { it.exists() }
val hasReleaseSigning = resolvedKeystoreFile != null &&
    keystorePasswordProp != null &&
    keyAliasProp != null &&
    keyPasswordProp != null

android {
    namespace = "com.openword.app"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.openword.ap"
        minSdk = 26
        targetSdk = 35
        versionCode = 10
        versionName = "3.0.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        buildConfigField("String", "API_BASE_URL", "\"$apiBaseUrl\"")
    }

    signingConfigs {
        create("release") {
            if (hasReleaseSigning) {
                storeFile = resolvedKeystoreFile
                storePassword = keystorePasswordProp
                keyAlias = keyAliasProp
                keyPassword = keyPasswordProp
            }
        }
    }

    buildTypes {
        release {
            manifestPlaceholders["usesCleartextTraffic"] = "false"
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
            if (hasReleaseSigning) {
                signingConfig = signingConfigs.getByName("release")
            }
        }
        debug {
            // Lets a debug build talk to a backend on this computer.
            manifestPlaceholders["usesCleartextTraffic"] = "true"
            isMinifyEnabled = false
            if (hasReleaseSigning) {
                signingConfig = signingConfigs.getByName("release")
            }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }

    kotlinOptions {
        jvmTarget = "21"
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.core.splashscreen)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.navigation.compose)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.extended)

    implementation(libs.androidx.security.crypto)
    implementation(libs.androidx.datastore.preferences)

    implementation(libs.retrofit.core)
    implementation(libs.retrofit.kotlinx.serialization)
    implementation(libs.okhttp.core)
    implementation(libs.okhttp.logging)
    implementation(libs.kotlinx.serialization.json)

    implementation(libs.coil.compose)
    implementation(libs.coil.network.okhttp)
    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.messaging)

    debugImplementation(libs.androidx.compose.ui.tooling)
    debugImplementation(libs.androidx.compose.ui.test.manifest)

    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
}
