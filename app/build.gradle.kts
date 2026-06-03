import org.gradle.api.tasks.Sync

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

    }

    signingConfigs {
        create("platform") {
            storeFile = file("platform.jks")
            storePassword = "android"
            keyAlias = "platform"
            keyPassword = "android"
        }
    }

    buildTypes {
        debug {
            signingConfig = signingConfigs.getByName("platform")
        }
        release {
            signingConfig = signingConfigs.getByName("platform")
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
        aidl =true
    }
    sourceSets {
        getByName("debug") {
            assets.srcDir(layout.buildDirectory.dir("generated/injectorAssets/debug"))
        }
        getByName("release") {
            assets.srcDir(layout.buildDirectory.dir("generated/injectorAssets/release"))
        }
    }
}

android.applicationVariants.configureEach {
    val buildType = buildType.name
    val variantName = name.replaceFirstChar { it.uppercase() }
    val assetsDir = layout.buildDirectory.dir("generated/injectorAssets/$buildType")

    val syncInjectorAssets = tasks.register<Sync>("syncInjectorAssets$variantName") {
        group = "build"
        description = "Extract injector $buildType payload into app assets"
        dependsOn(":injector:assemble$variantName")

        val injectorApk = project(":injector").layout.buildDirectory
            .file("outputs/apk/$buildType/injector.apk")

        inputs.file(injectorApk)
        outputs.dir(assetsDir)

        from(injectorApk.map { zipTree(it.asFile) }) {
            include("classes.dex")
            rename { "injector.dex" }
        }
        from(injectorApk.map { zipTree(it.asFile) }) {
            include("lib/**")
        }
        into(assetsDir)
    }

    mergeAssetsProvider.configure {
        dependsOn(syncInjectorAssets)
    }

    listOf(
        "generate${variantName}LintVitalReportModel",
        "lintVitalAnalyze${variantName}",
    ).forEach { taskName ->
        tasks.matching { it.name == taskName }.configureEach {
            dependsOn(syncInjectorAssets)
        }
    }
}

dependencies {
    implementation(libs.appcompat)
    implementation(libs.material)
    implementation(libs.activity)
    implementation(libs.constraintlayout)
    implementation(libs.guava )
    implementation("org.dom4j:dom4j:2.2.0")
    implementation("com.android.tools.build:apksig:8.11.0")
    implementation("com.github.sunilpaulmathew.sCommon:fileutils:0a9f4f410f")
    implementation(project(":api"))
    implementation(libs.baksmali)
    implementation(libs.smali)
    // Lua 引擎
    implementation("org.luaj:luaj-jse:3.0.1")
    // Sora Editor - 专业代码编辑器
    implementation("io.github.Rosemoe.sora-editor:editor:0.23.4")
//    implementation("net.dongliu:apk-parser:+")

}
