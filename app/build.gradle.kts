plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.compose.compiler)
}

// Version: counts up automatically with every CI run, so updates install over the old app.
val ciRun = System.getenv("GITHUB_RUN_NUMBER")?.toIntOrNull()
val appVersionCode = ciRun ?: 1
val appVersionName = "1.0.${ciRun ?: 0}"

// Signing key comes only from environment variables (GitHub Secrets in CI). Never from the repo.
val keystorePath: String? = System.getenv("TURBO_KEYSTORE_PATH")

android {
    namespace = "de.omaturbo.app"
    compileSdk {
        version = release(37) { minorApiLevel = 2 }
    }

    defaultConfig {
        applicationId = "de.omaturbo.app"
        minSdk = 30
        targetSdk = 37
        versionCode = appVersionCode
        versionName = appVersionName
    }

    signingConfigs {
        if (keystorePath != null) {
            create("release") {
                storeFile = file(keystorePath)
                storePassword = System.getenv("TURBO_KEYSTORE_PASSWORD")
                keyAlias = System.getenv("TURBO_KEY_ALIAS")
                keyPassword = System.getenv("TURBO_KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            if (keystorePath != null) signingConfig = signingConfigs.getByName("release")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        buildConfig = false
    }

    packaging {
        resources.excludes += "/META-INF/{AL2.0,LGPL2.1}"
    }

    testOptions {
        unitTests.isIncludeAndroidResources = true
        unitTests.all { test ->
            // Screenshots of the screens are only rendered on request: ./gradlew :app:testDebugUnitTest -Pscreenshots
            if (!project.hasProperty("screenshots")) {
                test.exclude("**/ScreenshotTest*")
                test.failOnNoDiscoveredTests = false // the app module has no other unit tests yet
            }
            test.systemProperty("turbo.screenshots", project.hasProperty("screenshots").toString())
            test.systemProperty("turbo.screenshotDir", rootProject.file("docs/screenshots").absolutePath)
        }
    }

    dependenciesInfo {
        // No Google-encrypted dependency metadata block in the APK.
        includeInApk = false
        includeInBundle = false
    }
}

dependencies {
    implementation(project(":core"))
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.foundation)
    implementation(libs.compose.material3)
    implementation(libs.compose.material.icons.core)
    implementation(libs.kotlinx.coroutines.android)
    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
    testImplementation(platform(libs.compose.bom))
    testImplementation(libs.compose.ui.test.junit4)
    debugImplementation(libs.compose.ui.test.manifest)
}
