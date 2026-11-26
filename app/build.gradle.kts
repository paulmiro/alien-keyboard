import com.android.build.api.variant.ApplicationAndroidComponentsExtension

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

val xingyuDir = rootProject.layout.projectDirectory.dir("third_party/xingyu")

android {
    namespace = "de.paulmiro.alienkeyboard"
    compileSdk = 36

    defaultConfig {
        applicationId = "de.paulmiro.alienkeyboard"
        minSdk = 26
        targetSdk = 36
        versionCode = providers.gradleProperty("appVersionCode").get().toInt()
        versionName = providers.gradleProperty("appVersionName").get()
    }

    signingConfigs {
        // Release signing comes from the environment (CI secrets); without it, release builds are unsigned.
        val store = System.getenv("SIGNING_KEYSTORE_FILE")
        if (store != null) {
            create("release") {
                storeFile = file(store)
                storePassword = System.getenv("SIGNING_KEYSTORE_PASSWORD")
                keyAlias = System.getenv("SIGNING_KEY_ALIAS")
                keyPassword = System.getenv("SIGNING_KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = signingConfigs.findByName("release")
        }
        debug {
            applicationIdSuffix = ".debug"
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    packaging {
        resources.excludes += "/META-INF/{AL2.0,LGPL2.1}"
    }

    testOptions {
        unitTests.isIncludeAndroidResources = true
        unitTests.all {
            it.systemProperty("test.out", layout.buildDirectory.dir("test-out").get().asFile.absolutePath)
            // Robolectric runs offline; Gradle fetches its Android runtime jar (see robolectricRuntime).
            it.systemProperty("robolectric.offline", "true")
            it.systemProperty("robolectric.dependency.dir", robolectricDir.get().asFile.absolutePath)
            it.dependsOn(copyRobolectricRuntime)
        }
    }
}

kotlin {
    compilerOptions.jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
}

val coreTool: Configuration by configurations.creating
val robolectricRuntime: Configuration by configurations.creating { isTransitive = false }
val robolectricDir = layout.buildDirectory.dir("robolectric-runtime")
val copyRobolectricRuntime by tasks.registering(Copy::class) {
    from(robolectricRuntime)
    into(robolectricDir)
}

dependencies {
    implementation(project(":core"))
    coreTool(project(":core"))

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime)
    implementation(libs.androidx.lifecycle.viewmodel)
    implementation(libs.androidx.savedstate)
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.foundation)
    implementation(libs.compose.material3)
    implementation(libs.compose.ui.tooling.preview)
    debugImplementation(libs.compose.ui.tooling)

    testImplementation(libs.junit)
    testImplementation(libs.kotlin.test)
    testImplementation(libs.robolectric)
    testImplementation(platform(libs.compose.bom))
    testImplementation(libs.compose.ui.test.junit4)
    debugImplementation(libs.compose.ui.test.manifest)
    robolectricRuntime("org.robolectric:android-all-instrumented:15-robolectric-13954326-i7")
}

/** Verifies the Xingyu data and converts it into the binary lexicon asset bundled with the app. */
abstract class GenerateGlyphAsset : JavaExec() {
    @get:OutputDirectory
    abstract val outputDir: DirectoryProperty
}

val generateGlyphAsset by tasks.registering(GenerateGlyphAsset::class) {
    group = "xingyu"
    description = "Verifies the Xingyu data and generates the lexicon asset."
    classpath = coreTool
    mainClass.set("de.paulmiro.alienkeyboard.core.tools.XingyuToolKt")
    inputs.dir(xingyuDir.dir("source"))
    inputs.property("xingyuHead", providers.exec {
        commandLine("git", "-C", xingyuDir.asFile.absolutePath, "rev-parse", "HEAD")
        isIgnoreExitValue = true
    }.standardOutput.asText)
    outputDir.set(layout.buildDirectory.dir("generated/glyphAssets"))
    argumentProviders += CommandLineArgumentProvider {
        listOf("generate", xingyuDir.asFile.absolutePath, outputDir.get().file("lexicon.bin").asFile.absolutePath)
    }
}

extensions.getByType<ApplicationAndroidComponentsExtension>().onVariants { variant ->
    variant.sources.assets?.addGeneratedSourceDirectory(generateGlyphAsset, GenerateGlyphAsset::outputDir)
}
