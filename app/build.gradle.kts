plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

val cardHost: String = providers.gradleProperty("cardHost").getOrElse("nassoskranidiotis.github.io")
val cardPath: String = providers.gradleProperty("cardPath").getOrElse("/contactqr")

android {
    namespace = "com.contactqr"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.contactqr"
        minSdk = 26
        targetSdk = 35
        versionCode = 9
        versionName = "0.4.1"

        buildConfigField("String", "CARD_HOST", "\"$cardHost\"")
        buildConfigField("String", "CARD_PATH", "\"$cardPath\"")
        manifestPlaceholders["cardHost"] = cardHost
        manifestPlaceholders["cardPath"] = cardPath
    }

    buildTypes {
        release {
            isMinifyEnabled = false
        }
    }

    // Όνομα του αρχείου εγκατάστασης: contactqr-v<versionName>.apk
    // Αυξάνουμε τους αριθμούς versionCode/versionName πάνω σε κάθε νέο build.
    applicationVariants.all {
        outputs.all {
            (this as com.android.build.gradle.internal.api.BaseVariantOutputImpl).outputFileName = "contactqr-v${defaultConfig.versionName}.apk"
        }
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2024.10.01"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.core:core-ktx:1.15.0")
    // Δημιουργία εικόνας QR (μόνο η βιβλιοθήκη core, χωρίς Google Play services).
    implementation("com.google.zxing:core:3.5.3")
}
