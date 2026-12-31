import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.google.services)
    alias(libs.plugins.secrets)
    alias(libs.plugins.crashlytics)
}

android {
    namespace = "com.lamti.capturetheflag"
    compileSdk { version = release(37) { minorApiLevel = 2 } }

    defaultConfig {
        applicationId = "com.lamti.capturetheflag"
        minSdk = 24
        targetSdk = 37
        versionCode = 16
        versionName = "1.16"

        // The real keys come from local.properties.
        manifestPlaceholders["AR_CLOUD_ANCHORS_KEY"] = ""
        manifestPlaceholders["MAPS_API_KEY"] = ""
    }
    buildTypes {
        release {
            isMinifyEnabled = false
        }
    }
    buildFeatures {
        compose = true
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    packaging {
        resources.excludes += "/META-INF/{AL2.0,LGPL2.1}"
    }
}

kotlin {
    compilerOptions { jvmTarget.set(JvmTarget.JVM_17) }
}

dependencies {
    implementation(projects.shared)

    implementation(libs.androidx.appcompat)
    implementation(libs.material)
    implementation(libs.androidx.core.splashscreen)
    implementation(libs.androidx.activity.compose)
    implementation(libs.cmp.ui)
    implementation(libs.koin.android)
    implementation(libs.napier)

    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.analytics)
    implementation(libs.firebase.crashlytics)
}

secrets {
    defaultPropertiesFileName = "local.properties"
}
