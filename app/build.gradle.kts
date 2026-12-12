import java.io.File

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
}

val appSyncEndpoint: String = (project.findProperty("skyplus.sync.endpoint") as String?) ?: ""
val appSyncApiKey: String = (project.findProperty("skyplus.sync.apiKey") as String?) ?: ""
val appSyncRegion: String = (project.findProperty("skyplus.sync.region") as String?) ?: "ap-south-1"

// Cognito values are not secrets: the client id is public by design (a public client has no
// secret at all), and the domain is visible in the browser tab during sign-in. They still arrive
// from gradle.properties so a fork can point at its own pool.
val cognitoDomain: String =
    (project.findProperty("skyplus.cognito.domain") as String?)
        ?: "ap-south-1roeuf0l9s.auth.ap-south-1.amazoncognito.com"
val cognitoClientId: String =
    (project.findProperty("skyplus.cognito.clientId") as String?) ?: "788s2lpvnh5dh7vkk9p5o5altm"
val cognitoRegion: String =
    (project.findProperty("skyplus.cognito.region") as String?) ?: "ap-south-1"

// Stable signing: the keystore never lives in the repository. CI writes it to a temp
// path and passes the four values through the environment. When they are absent the
// build falls back to the normal debug key, so the pipeline never breaks.
val stableKeystorePath: String = System.getenv("SKYPLUS_KEYSTORE_PATH") ?: ""
val stableKeystorePassword: String = System.getenv("SKYPLUS_KEYSTORE_PASSWORD") ?: ""
val mediaUploadUrl: String =
    (project.findProperty("skyplus.media.uploadUrl") as String?)
        ?: System.getenv("SKYPLUS_MEDIA_UPLOAD_URL")
        ?: ""

val stableKeyAlias: String = System.getenv("SKYPLUS_KEY_ALIAS") ?: "skyplus"
val stableKeyPassword: String = System.getenv("SKYPLUS_KEY_PASSWORD") ?: stableKeystorePassword
val stableKeystoreFile: File? =
    if (stableKeystorePath.isNotBlank()) File(stableKeystorePath) else null
val hasStableSigning: Boolean = stableKeystoreFile != null &&
    stableKeystoreFile.exists() &&
    stableKeystorePassword.isNotBlank()

/**
 * Room exports the schema it generates to app/schemas on every build.
 *
 * Without it a migration cannot be tested: there is nothing to compare a hand-written CREATE TABLE
 * against, and no way to build an old database in a test. The compiler says so itself when
 * exportSchema is true and this argument is missing.
 */
ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}


android {
    namespace = "com.skyplus.shopping"

    testOptions {
        unitTests {
            // Robolectric needs the app's resources, and the migration test reads the exported
            // schemas as assets - that is how it builds a version 10 database to migrate.
            isIncludeAndroidResources = true

            all {
                // One JVM per test class. Robolectric keeps a per-JVM file system and a native
                // SQLite binding; two Robolectric classes sharing a JVM fight over both, and the
                // migration test then fails with a FileSystemAlreadyExistsException or a missing
                // native binding - a failure in the test harness, not in the app. Slower, and the
                // only arrangement that is deterministic.
                it.forkEvery = 1
            }
        }
    }

    sourceSets {
        // The exported schemas are what let a test build an old database and prove a migration
        // keeps every row in it. They go in the *debug* assets because that is the set Robolectric
        // packages for a unit test; the test source set's own assets are not merged into it. Debug
        // only, so a release APK never carries them.
        getByName("debug") {
            assets.srcDirs(files("$projectDir/schemas"))
        }
    }

    compileSdk = 35

    defaultConfig {
        applicationId = "com.skyplus.shopping"
        minSdk = 24
        targetSdk = 35
        // Every CI run gets its own version, so two builds can never look identical on a phone and
        // the Play Store never sees the same versionCode twice. The defaults are for a local build,
        // where there is no run number to use.
        versionCode = (project.findProperty("skyplus.versionCode") as String?)?.toInt() ?: 10
        versionName = (project.findProperty("skyplus.versionName") as String?) ?: "1.7.2"
        vectorDrawables { useSupportLibrary = true }

        // Cloud sync values arrive from gradle.properties or CI secrets, never from git.
        buildConfigField("String", "APPSYNC_ENDPOINT", "\"$appSyncEndpoint\"")
        // Where photos go before a message references them. Blank until a bucket or upload endpoint
        // exists, and the app says so plainly rather than failing at the moment you tap send.
        buildConfigField("String", "MEDIA_UPLOAD_URL", "\"$mediaUploadUrl\"")
        buildConfigField("String", "APPSYNC_API_KEY", "\"$appSyncApiKey\"")
        buildConfigField("String", "APPSYNC_REGION", "\"$appSyncRegion\"")
        buildConfigField("String", "COGNITO_DOMAIN", "\"$cognitoDomain\"")
        buildConfigField("String", "COGNITO_CLIENT_ID", "\"$cognitoClientId\"")
        buildConfigField("String", "COGNITO_REGION", "\"$cognitoRegion\"")
    }

    signingConfigs {
        if (hasStableSigning) {
            create("stable") {
                storeFile = stableKeystoreFile
                storePassword = stableKeystorePassword
                keyAlias = stableKeyAlias
                keyPassword = stableKeyPassword
                storeType = "PKCS12"
            }
        }
    }

    buildTypes {
        debug {
            // Same identity for debug and release: a debug APK can be replaced by a
            // release build later without an uninstall.
            signingConfig = if (hasStableSigning) {
                signingConfigs.getByName("stable")
            } else {
                signingConfigs.getByName("debug")
            }
        }
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            signingConfig = if (hasStableSigning) {
                signingConfigs.getByName("stable")
            } else {
                signingConfigs.getByName("debug")
            }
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

    // Pinned on purpose. androidx.biometric 1.1.0 depends on fragment 1.2.5, and that version's
    // FragmentActivity checks every request code against 0xffff. The Activity Result API hands it a
    // random code up to Integer.MAX_VALUE, so every launcher - photo picker, camera, video, mic,
    // permission prompt - threw "Can only use lower 16 bits for requestCode". Fragment 1.3 fixed
    // that check; naming a current version here is what stops the transitive 1.2.5 from winning.
    implementation(libs.androidx.fragment)

    // Reads the rotation a camera writes into the file. Without it, a portrait photo taken on most
    // Android phones arrives sideways, because the pixels are landscape and the EXIF tag says how to
    // turn them.
    implementation(libs.androidx.exifinterface)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.ui)
    implementation(libs.androidx.ui.graphics)
    implementation(libs.androidx.ui.tooling.preview)
    implementation(libs.androidx.material3)
    implementation(libs.androidx.material.icons.extended)

    // A WebSocket, which is the one thing plain HTTP cannot do: AppSync pushes changes
    // down this connection instead of being asked every twenty seconds.
    implementation(libs.okhttp)

    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)

    implementation(libs.androidx.datastore.preferences)

    // QR: core draws the code, embedded drives the camera. The embedded library ships its own
    // capture activity, so there is no CameraX plumbing to get wrong - and camera permission is
    // requested by that activity rather than by hand.
    implementation(libs.zxing.core)
    implementation(libs.zxing.embedded)

    // App lock. Small, AndroidX, and the only supported way to get a consistent biometric prompt
    // across the Android versions this app supports.
    implementation(libs.androidx.biometric)

    // Money arithmetic gets tests. Everything else is proved by the build; the split is the one
    // place where being wrong is silent and expensive.
    testImplementation(libs.junit)
    // Test-only: Room's migration helper, and the JVM Android runtime that lets it run here.
    // Neither is packaged into the app.
    testImplementation(libs.androidx.room.testing)
    testImplementation(libs.robolectric)

    debugImplementation(libs.androidx.ui.tooling)
}
