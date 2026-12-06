plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "com.wearbrowser.app"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.wearbrowser.app"
        minSdk = 26
        targetSdk = 34
        versionCode = 3
        versionName = "1.1.1"
    }

    signingConfigs {
        create("shared") {
            storeFile = rootProject.file("signing/wearbrowser.jks")
            storePassword = "wearbrowser123"
            keyAlias = "wearbrowser"
            keyPassword = "wearbrowser123"
        }
    }

    buildTypes {
        debug {
            signingConfig = signingConfigs.getByName("shared")
        }
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName("shared")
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
    }
    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
            excludes += "META-INF/versions/9/OSGI-INF/MANIFEST.MF"
        }
    }
}

val embedWearDebugApk by tasks.registering(Copy::class) {
    dependsOn(":wear:assembleDebug")
    from(project(":wear").layout.buildDirectory.file("outputs/apk/debug/wear-debug.apk"))
    into(layout.projectDirectory.dir("src/main/assets"))
    rename { "wear-browser-watch.apk" }
}

val embedWearReleaseApk by tasks.registering(Copy::class) {
    dependsOn(":wear:assembleRelease")
    from(project(":wear").layout.buildDirectory.file("outputs/apk/release/wear-release.apk"))
    into(layout.projectDirectory.dir("src/main/assets"))
    rename { "wear-browser-watch.apk" }
}

tasks.configureEach {
    if (name == "mergeDebugAssets") {
        dependsOn(embedWearDebugApk)
    } else if (name == "mergeReleaseAssets" ||
        name == "lintVitalAnalyzeRelease" ||
        name == "generateReleaseLintVitalReportModel"
    ) {
        dependsOn(embedWearReleaseApk)
    }
}

dependencies {
    implementation(project(":shared"))
    implementation(platform("androidx.compose:compose-bom:2024.10.01"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.fragment:fragment-ktx:1.8.5")
    implementation("com.google.android.gms:play-services-wearable:18.2.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-play-services:1.9.0")
    implementation("com.github.MuntashirAkon:libadb-android:3.1.1")
    implementation("org.bouncycastle:bcpkix-jdk15to18:1.81")
    implementation("org.lsposed.hiddenapibypass:hiddenapibypass:4.3")
}
