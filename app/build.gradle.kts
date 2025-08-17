plugins {
    alias(libs.plugins.android.application)
}

android {
    namespace = "com.jimo.app"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.jimo.app"
        minSdk = 24
        targetSdk = 36
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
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
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures{
        viewBinding = true
    }
}

dependencies {
    implementation(libs.appcompat)
    implementation(libs.material)
    implementation(libs.activity)
    implementation(libs.constraintlayout)
    testImplementation(libs.junit)
    androidTestImplementation(libs.ext.junit)
    androidTestImplementation(libs.espresso.core)
    implementation("org.dom4j:dom4j:2.2.0")
    implementation("com.android.tools.build:apksig:8.11.0")
    implementation("com.github.sunilpaulmathew.sCommon:fileutils:0a9f4f410f")

    implementation(project(":api"))
}