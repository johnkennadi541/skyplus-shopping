plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
}

val appSyncEndpoint: String = (project.findProperty("skyplus.sync.endpoint") as String?) ?: ""
val appSyncApiKey: String = (project.findProperty("skyplus.sync.apiKey") as String?) ?: ""
val appSyncRegion: String = (project.findProperty("skyplus.sync.region") as String?) ?: "ap-south-1"

android {
    namespace = "com.skyplus.shopping"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.skyplus.shopping"
        minSdk = 24
        targetSdk = 35
        versionCode = 3
        versionName = "1.2.0"
        vectorDrawables { useSupportLibrary = true }

        // Cloud sync values arrive from gradle.properties or CI secrets, never from git.
        buildConfigField("String", "APPSYNC_ENDPOINT", "\"$appSyncEndpoint\"")
        buildConfigField("String", "APPSYNC_API_KEY", "\"$appSyncApiKey\"")
        buildConfigField("String", "APPSYNC_REGION", "\"$appSyncRegion\"")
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
        }
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.activity.compose)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.ui)
    implementation(libs.androidx.ui.graphics)
    implementation(libs.androidx.ui.tooling.preview)
    implementation(libs.androidx.material3)
    implementation(libs.androidx.material.icons.extended)

    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)

    implementation(libs.androidx.datastore.preferences)

    debugImplementation(libs.androidx.ui.tooling)
}
