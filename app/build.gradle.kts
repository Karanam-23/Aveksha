import java.util.Properties
import java.io.FileInputStream

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("com.google.gms.google-services")
}

android {
    namespace = "com.example.smartcctv.app"
    compileSdk = 35

    signingConfigs {
        create("release") {
            storeFile = file("C:/Users/saida/AvekshaKeystore.jks")
            storePassword = "Internship@cctv"
            keyAlias = "aveksha_key"
            keyPassword = "Internship@cctv"
        }
    }

    defaultConfig {
        applicationId = "com.example.smartcctv.app"
        minSdk = 23
        targetSdk = 35
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner =
            "androidx.test.runner.AndroidJUnitRunner"

        vectorDrawables {
            useSupportLibrary = true
        }

        val properties = Properties()
        val localPropertiesFile =
            project.rootProject.file("local.properties")

        if (localPropertiesFile.exists()) {
            properties.load(
                FileInputStream(localPropertiesFile)
            )
        }

        val fcmKey =
            properties.getProperty("FCM_SERVER_KEY") ?: ""

        buildConfigField(
            "String",
            "FCM_SERVER_KEY",
            "\"$fcmKey\""
        )
    }

    buildTypes {
        release {
            signingConfig =
                signingConfigs.getByName("release")

            isMinifyEnabled = false
            isShrinkResources = false

            proguardFiles(
                getDefaultProguardFile(
                    "proguard-android-optimize.txt"
                ),
                "proguard-rules.pro"
            )
        }
    }

    compileOptions {
        sourceCompatibility =
            JavaVersion.VERSION_1_8

        targetCompatibility =
            JavaVersion.VERSION_1_8
    }

    kotlinOptions {
        jvmTarget = "1.8"
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    androidResources {
        noCompress += "tflite"
    }

    composeOptions {
        kotlinCompilerExtensionVersion =
            "1.5.14"
    }

    packaging {
        resources {
            excludes +=
                "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

dependencies {

    val composeBom =
        platform(
            "androidx.compose:compose-bom:2024.10.01"
        )

    implementation(composeBom)

    implementation(
        "androidx.compose.material3:material3"
    )

    implementation(
        "androidx.compose.material:material-icons-extended"
    )

    implementation(
        "androidx.navigation:navigation-compose:2.8.5"
    )

    implementation(
        "androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7"
    )

    implementation(
        "androidx.lifecycle:lifecycle-runtime-compose:2.8.7"
    )

    implementation(
        "androidx.lifecycle:lifecycle-runtime-ktx:2.8.7"
    )

    implementation(
        "androidx.activity:activity-compose:1.9.3"
    )

    implementation(
        "androidx.fragment:fragment-ktx:1.8.5"
    )

    implementation(
        "androidx.core:core-ktx:1.15.0"
    )

    implementation(
        "com.google.android.gms:play-services-auth:21.2.0"
    )

    val firebaseBom =
        platform(
            "com.google.firebase:firebase-bom:33.7.0"
        )

    implementation(firebaseBom)

    implementation(
        "com.google.firebase:firebase-auth-ktx"
    )

    implementation(
        "com.google.firebase:firebase-firestore-ktx"
    )

    implementation(
        "com.google.firebase:firebase-messaging-ktx"
    )

    val cameraVersion = "1.3.1"

    implementation(
        "androidx.camera:camera-core:$cameraVersion"
    )

    implementation(
        "androidx.camera:camera-camera2:$cameraVersion"
    )

    implementation(
        "androidx.camera:camera-lifecycle:$cameraVersion"
    )

    implementation(
        "androidx.camera:camera-view:$cameraVersion"
    )

    implementation(
        "io.socket:socket.io-client:2.1.0"
    ) {
        exclude(
            group = "org.json",
            module = "json"
        )
    }

    implementation(
        "org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0"
    )

    implementation(
        "org.jetbrains.kotlinx:kotlinx-coroutines-play-services:1.9.0"
    )

    implementation(
        "io.coil-kt:coil-compose:2.7.0"
    )

    implementation(
        "com.google.accompanist:accompanist-permissions:0.34.0"
    )

    implementation(
        "androidx.datastore:datastore-preferences:1.0.0"
    )

    implementation(
        "androidx.biometric:biometric:1.1.0"
    )

    implementation(
        "com.google.mlkit:object-detection:17.0.2"
    )

    implementation(
        "com.google.guava:guava:33.2.1-android"
    )

    implementation(
        "io.github.webrtc-sdk:android:125.6422.03"
    )

    implementation(
        "org.tensorflow:tensorflow-lite:2.14.0"
    )

    implementation(
        "org.tensorflow:tensorflow-lite-gpu:2.14.0"
    )

    implementation(
        "org.tensorflow:tensorflow-lite-support:0.4.4"
    )

    val media3Version = "1.1.1"

    implementation(
        "androidx.media3:media3-exoplayer:$media3Version"
    )

    implementation(
        "androidx.media3:media3-ui:$media3Version"
    )

    implementation(
        "androidx.lifecycle:lifecycle-process:2.8.7"
    )

    testImplementation(
        "junit:junit:4.13.2"
    )

    androidTestImplementation(
        "androidx.test.ext:junit:1.2.1"
    )

    androidTestImplementation(
        "androidx.test.espresso:espresso-core:3.6.1"
    )
}