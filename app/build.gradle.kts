import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
    alias(libs.plugins.androidx.baselineprofile.consumer)
}

// Release signing comes from keystore.properties in the repo root (gitignored; format and the
// one-time keytool command are in docs/release.md). Without that file the release build still
// assembles, just unsigned, so CI and other machines need no secrets.
val keystoreFile = rootProject.file("keystore.properties")
val keystoreProps = Properties().apply {
    if (keystoreFile.exists()) keystoreFile.inputStream().use { load(it) }
}

android {
    namespace = "com.abdullah.omniplay"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.abdullah.omniplay"
        minSdk = 26
        targetSdk = 36
        versionCode = 1
        versionName = "0.1.0"
    }

    signingConfigs {
        if (keystoreFile.exists()) {
            create("release") {
                fun prop(key: String) = requireNotNull(keystoreProps.getProperty(key)) {
                    "keystore.properties is missing '$key' (see docs/release.md)"
                }
                storeFile = rootProject.file(prop("storeFile"))
                storePassword = prop("storePassword")
                keyAlias = prop("keyAlias")
                keyPassword = prop("keyPassword")
            }
        }
    }

    buildTypes {
        // A debug build installs next to the signed release, under its own name and icon colour,
        // so testing never touches the app and data the owner actually uses.
        debug {
            applicationIdSuffix = ".debug"
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = when {
                keystoreFile.exists() -> signingConfigs.getByName("release")
                // For local testing of the minified build only (installs over the debug app).
                // Never use this for an APK that is handed to anyone.
                project.findProperty("signReleaseWithDebugKey") == "true" -> signingConfigs.getByName("debug")
                else -> null
            }
        }
        // What :baselineprofile installs: the first to record the profile, the second to measure.
        // Always the debug key and an id of their own, so they can never replace an installed
        // release. Written out here because the plugin that would add them
        // (androidx.baselineprofile.apptarget) breaks KSP; see docs/baseline-profile.md.
        for (name in listOf("nonMinifiedRelease", "benchmarkRelease")) {
            create(name) {
                initWith(getByName("release"))
                applicationIdSuffix = ".benchmark"
                signingConfig = signingConfigs.getByName("debug")
                isProfileable = true
                // The profile must hold the real names; R8 translates them in the release build.
                if (name == "nonMinifiedRelease") {
                    isMinifyEnabled = false
                    isShrinkResources = false
                }
            }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlin {
        compilerOptions {
            jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
        }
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

ksp {
    // The history of userdata.db's schema, needed to write and check migrations.
    arg("room.schemaLocation", "$projectDir/schemas")
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.documentfile)
    implementation(libs.androidx.palette)
    implementation(libs.kotlinx.coroutines.android)

    implementation(libs.androidx.media3.exoplayer)
    // Software audio decoders (AC3, E-AC3, DTS, TrueHD) that MediaCodec lacks on many phones.
    // Built by .github/workflows/ffmpeg-decoder.yml; see docs/ffmpeg-decoder.md.
    implementation(files("libs/media3-decoder-ffmpeg.aar"))
    // LGPL libmpv, arm64-v8a only. Built by the omniplay-libmpv repo; see docs/libmpv.md.
    implementation(files("libs/libmpv-lgpl-arm64.aar"))
    implementation(libs.androidx.media3.ui)
    implementation(libs.androidx.media3.session)
    implementation(libs.androidx.media3.common)
    implementation(libs.androidx.media3.datasource)

    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.extended)
    debugImplementation(libs.androidx.compose.ui.tooling)

    testImplementation(libs.junit)

    baselineProfile(project(":baselineprofile"))
}
