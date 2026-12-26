import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
}

val versionPropertiesFile = rootProject.file("version.properties")
val versionProperties = Properties().apply {
    if (!versionPropertiesFile.exists()) {
        throw GradleException("Missing required version.properties at ${versionPropertiesFile.absolutePath}")
    }
    versionPropertiesFile.inputStream().use(::load)
}
val appVersionCode = versionProperties.getProperty("VERSION_CODE")?.trim()?.toIntOrNull()
    ?: throw GradleException("version.properties must define an integer VERSION_CODE")
val appVersionName = versionProperties.getProperty("VERSION_NAME")?.trim()?.takeIf { it.isNotEmpty() }
    ?: throw GradleException("version.properties must define a non-empty VERSION_NAME")

val keystorePropertiesFile = rootProject.file("keystore.properties")
val keystoreProperties = Properties().apply {
    if (keystorePropertiesFile.exists()) {
        keystorePropertiesFile.inputStream().use(::load)
    }
}

val isCi = System.getenv("CI") == "true"
val isReleaseRequested = gradle.startParameter.taskNames.any {
    it.contains("release", ignoreCase = true)
}

// Local builds read strictly from keystore.properties; CI also accepts KEYSTORE_* env vars.
val releaseStorePath = keystoreProperties.getProperty("storeFile")?.trim()
    ?: System.getenv("KEYSTORE_PATH")?.trim()
val releaseStorePassword = keystoreProperties.getProperty("storePassword")?.trim()
    ?: System.getenv("KEYSTORE_PASSWORD")?.trim()
val releaseKeyAlias = keystoreProperties.getProperty("keyAlias")?.trim()
    ?: System.getenv("KEY_ALIAS")?.trim()
val releaseKeyPassword = keystoreProperties.getProperty("keyPassword")?.trim()
    ?: System.getenv("KEY_PASSWORD")?.trim()
val releaseStoreFile = releaseStorePath?.takeIf { it.isNotEmpty() }?.let { rootProject.file(it) }

val hasReleaseSigning = releaseStoreFile != null &&
    releaseStoreFile.exists() &&
    !releaseStorePassword.isNullOrEmpty() &&
    !releaseKeyAlias.isNullOrEmpty() &&
    !releaseKeyPassword.isNullOrEmpty()

if (isReleaseRequested && !hasReleaseSigning && !isCi) {
    throw GradleException(
        "Local release build requires keystore.properties pointing to an existing release keystore " +
            "(e.g. linkpad-release.jks). Refusing to fall back to debug signing."
    )
}

android {
    namespace = "com.example.linkpad"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.example.linkpad"
        minSdk = 24
        targetSdk = 37
        versionCode = appVersionCode
        versionName = appVersionName

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    signingConfigs {
        if (hasReleaseSigning) {
            create("release") {
                storeFile = releaseStoreFile
                storePassword = releaseStorePassword
                keyAlias = releaseKeyAlias
                keyPassword = releaseKeyPassword
                enableV1Signing = true
                enableV2Signing = true
                enableV3Signing = true
            }
        }
    }

    buildTypes {
        debug {
            applicationIdSuffix = ".debug"
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            signingConfig = when {
                hasReleaseSigning -> signingConfigs.getByName("release")
                isCi -> signingConfigs.getByName("debug")
                else -> null
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
}

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.fragment.ktx)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.extended)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.core.splashscreen)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.navigation.compose)

    // Room
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)

    // Coil 3
    implementation(libs.coil3.compose)
    implementation(libs.coil3.network.okhttp)

    // Metadata Extraction & Local Thumbnail Downloading
    implementation(libs.okhttp)
    implementation(libs.jsoup)

    // Security & Preferences
    implementation(libs.androidx.biometric)
    implementation(libs.androidx.datastore.preferences)

    // WorkManager Reminders
    implementation(libs.androidx.work.runtime.ktx)

    // Coroutines & Serialization
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.serialization.json)

    testImplementation(libs.junit)
    testImplementation(libs.sqlite.jdbc)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)
}
