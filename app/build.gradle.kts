import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
}

val localProperties = Properties().apply {
    val localPropertiesFile = rootProject.file("local.properties")
    if (localPropertiesFile.exists()) {
        localPropertiesFile.inputStream().use { load(it) }
    }
}

android {
    namespace = "studio.aircast.link"
    compileSdk {
        version = release(36) {
            minorApiLevel = 1
        }
    }

    defaultConfig {
        applicationId = "studio.aircast.link"
        minSdk = 23
        targetSdk = 36
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        // Inject Google/Firebase configuration values dynamically from local.properties
        val gcmDefaultSenderId = localProperties.getProperty("gcm_defaultSenderId") ?: ""
        val googleApiKey = localProperties.getProperty("google_api_key") ?: ""
        val googleAppId = localProperties.getProperty("google_app_id") ?: ""
        val googleCrashReportingApiKey = localProperties.getProperty("google_crash_reporting_api_key") ?: ""
        val googleStorageBucket = localProperties.getProperty("google_storage_bucket") ?: ""
        val projectId = localProperties.getProperty("project_id") ?: ""
        val defaultBaseUrl = localProperties.getProperty("default_base_url") ?: "https://aircast.top/api/"

        resValue("string", "gcm_defaultSenderId", gcmDefaultSenderId)
        resValue("string", "google_api_key", googleApiKey)
        resValue("string", "google_app_id", googleAppId)
        resValue("string", "google_crash_reporting_api_key", googleCrashReportingApiKey)
        resValue("string", "google_storage_bucket", googleStorageBucket)
        resValue("string", "project_id", projectId)

        buildConfigField("String", "DEFAULT_BASE_URL", "\"${defaultBaseUrl}\"")
    }

    buildTypes {
        release {
            isMinifyEnabled = false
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
    buildFeatures {
        viewBinding = true
        resValues = true
        buildConfig = true
    }
}

tasks.withType<org.jetbrains.kotlin.gradle.tasks.KotlinCompile>().configureEach {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

dependencies {
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.constraintlayout)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.livedata.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.ktx)
    implementation(libs.androidx.navigation.fragment.ktx)
    implementation(libs.androidx.navigation.ui.ktx)
    implementation(libs.androidx.recyclerview)
    implementation(libs.material)
    
    // Networking and Serialization
    implementation(libs.retrofit)
    implementation(libs.retrofit.converter.gson)
    implementation(libs.okhttp)
    implementation(libs.gson)
    implementation(libs.play.services.auth)
    implementation(libs.facebook.login)

    // Firebase
    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.messaging)

    // StreamPack for SRT streaming
    implementation(libs.streampack.core)
    implementation(libs.streampack.srt)
    implementation(libs.streampack.ui)

    // QR Code scanner
    implementation(libs.zxing.android.embedded)

    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
}