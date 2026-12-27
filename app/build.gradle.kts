import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
}

android {
    namespace = "com.aurora.music"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.aurora.music"
        minSdk = 24
        targetSdk = 36
        // o GitHub Actions manda um número maior a cada build
        val code = System.getenv("VERSION_CODE")?.toIntOrNull() ?: 22
        versionCode = code
        versionName = "0.$code.0"
        buildConfigField("String", "REPO", "\"${System.getenv("GITHUB_REPOSITORY") ?: ""}\"")
        buildConfigField("boolean", "SIGNED", (System.getenv("KEYSTORE_FILE") != null).toString())
    }

    // duas versões do mesmo app: celular e TV box (a TV já abre no modo TV e tem outro id, então convivem)
    flavorDimensions += "device"
    productFlavors {
        create("phone") {
            dimension = "device"
            buildConfigField("boolean", "TV_BUILD", "false")
        }
        create("tv") {
            dimension = "device"
            applicationIdSuffix = ".tv"
            versionNameSuffix = "-tv"
            buildConfigField("boolean", "TV_BUILD", "true")
        }
    }

    val keystore = System.getenv("KEYSTORE_FILE")
    if (keystore != null) signingConfigs {
        create("fixa") {
            storeFile = file(keystore)
            storePassword = System.getenv("KEYSTORE_PASSWORD")
            keyAlias = "panda"
            keyPassword = System.getenv("KEYSTORE_PASSWORD")
        }
    }

    buildTypes {
        release {
            // chave fixa quando o GitHub tem o segredo; senão, a de debug (sem atualização pelo app)
            signingConfig = signingConfigs.getByName(if (keystore != null) "fixa" else "debug")
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
        }
    }

    compileOptions {
        isCoreLibraryDesugaringEnabled = true // java.time no Android 7
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

dependencies {
    coreLibraryDesugaring("com.android.tools:desugar_jdk_libs:2.1.5")
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.icons.extended)

    implementation(libs.androidx.media3.exoplayer)
    // DTS, TrueHD e AC3 por software (FFmpeg, GPL-3.0); a versão acompanha a do Media3
    implementation("org.jellyfin.media3:media3-ffmpeg-decoder:1.8.0+1")
    implementation(libs.androidx.media3.exoplayer.hls)
    implementation(libs.androidx.webkit)
    implementation(libs.androidx.media3.session)
    implementation(libs.androidx.media3.ui)

    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)

    implementation(libs.haze)
    implementation("com.google.android.gms:play-services-cast-framework:22.0.0")
    implementation("androidx.mediarouter:mediarouter:1.7.0")


    implementation("com.google.zxing:core:3.5.3")
    implementation("com.squareup.okhttp3:okhttp:4.12.0") // WebSocket da live (Modo Disputa)

    testImplementation("junit:junit:4.13.2")
}
