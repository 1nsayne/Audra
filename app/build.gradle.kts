import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    `maven-publish`
}

val versionPropsFile = rootProject.file("version.properties")
val versionProps = Properties().apply {
    if (versionPropsFile.exists()) {
        versionPropsFile.inputStream().use { load(it) }
    }
}
var vMajor = versionProps.getProperty("VERSION_MAJOR")?.toIntOrNull() ?: 1
var vMinor = versionProps.getProperty("VERSION_MINOR")?.toIntOrNull() ?: 1
var vPatch = versionProps.getProperty("VERSION_PATCH")?.toIntOrNull() ?: 0
var vCode = versionProps.getProperty("VERSION_CODE")?.toIntOrNull() ?: 6

val requestedTasks = gradle.startParameter.taskNames
val isDebugTestBuild = requestedTasks.any {
    it.contains("assembleDebug", ignoreCase = true) || it.contains("installDebug", ignoreCase = true)
}
val isReleaseBuild = requestedTasks.any {
    it.contains("Release", ignoreCase = true) || it.contains("publish", ignoreCase = true)
}
val skipAutoBump = project.hasProperty("noBump") ||
    !System.getenv("RELEASE_VERSION").isNullOrBlank() ||
    System.getenv("CI").equals("true", ignoreCase = true)

if (isDebugTestBuild && !isReleaseBuild && !skipAutoBump) {
    vPatch += 1
    vCode += 1
    versionProps.setProperty("VERSION_MAJOR", vMajor.toString())
    versionProps.setProperty("VERSION_MINOR", vMinor.toString())
    versionProps.setProperty("VERSION_PATCH", vPatch.toString())
    versionProps.setProperty("VERSION_CODE", vCode.toString())
    versionPropsFile.outputStream().use {
        versionProps.store(it, "Audra version - patch auto-increments on local debug test builds; release uses exact version")
    }
    println(">>> Audra test build bumped version to $vMajor.$vMinor.${vPatch.toString().padStart(2, '0')} (versionCode=$vCode)")
}

val releaseVersionName: String =
    System.getenv("RELEASE_VERSION")?.removePrefix("v")?.takeIf { it.isNotBlank() }
        ?: "$vMajor.$vMinor.${vPatch.toString().padStart(2, '0')}"
val semVerVersionCode: Int = run {
    val parts = releaseVersionName.substringBefore('-').split(".")
    val maj = parts.getOrNull(0)?.toIntOrNull() ?: vMajor
    val min = parts.getOrNull(1)?.toIntOrNull() ?: vMinor
    val pat = parts.getOrNull(2)?.toIntOrNull() ?: vPatch
    maj * 10_000 + min * 100 + pat
}
val resolvedVersionCode: Int = maxOf(vCode, semVerVersionCode)

tasks.register("printVersion") {
    doLast {
        println("Audra version: v$releaseVersionName (versionCode=$resolvedVersionCode)")
    }
}

tasks.register("bumpMinor") {
    doLast {
        val props = Properties().apply {
            if (versionPropsFile.exists()) versionPropsFile.inputStream().use { load(it) }
        }
        val nextMinor = (props.getProperty("VERSION_MINOR")?.toIntOrNull() ?: 1) + 1
        val nextCode = (props.getProperty("VERSION_CODE")?.toIntOrNull() ?: 6) + 1
        props.setProperty("VERSION_MAJOR", (props.getProperty("VERSION_MAJOR") ?: "1"))
        props.setProperty("VERSION_MINOR", nextMinor.toString())
        props.setProperty("VERSION_PATCH", "0")
        props.setProperty("VERSION_CODE", nextCode.toString())
        versionPropsFile.outputStream().use {
            props.store(it, "Audra version - patch auto-increments on local debug test builds; release uses exact version")
        }
        println(">>> Bumped minor version to ${props.getProperty("VERSION_MAJOR")}.$nextMinor.0 (versionCode=$nextCode)")
    }
}

android {
    namespace = "com.audra.music"
    compileSdk {
        version = release(36) {
            minorApiLevel = 1
        }
    }

    defaultConfig {
        applicationId = "com.audra.music"
        minSdk = 26
        targetSdk = 36
        versionCode = resolvedVersionCode
        versionName = releaseVersionName

        vectorDrawables {
            useSupportLibrary = true
        }
    }

    signingConfigs {
        create("release") {
            val localKeystorePropsFile = rootProject.file("keystore.properties")
            val localKeystoreProps = Properties().apply {
                if (localKeystorePropsFile.exists()) {
                    localKeystorePropsFile.inputStream().use { load(it) }
                }
            }

            val envKsPath = System.getenv("AUDRA_KEYSTORE_PATH")?.takeIf { it.isNotBlank() }
            val localKsPath = localKeystoreProps.getProperty("storeFile")?.takeIf { it.isNotBlank() }

            val resolvedKsFile = when {
                envKsPath != null && file(envKsPath).exists() -> file(envKsPath)
                localKsPath != null && rootProject.file(localKsPath).exists() -> rootProject.file(localKsPath)
                localKsPath != null && file(localKsPath).exists() -> file(localKsPath)
                else -> null
            }

            if (resolvedKsFile != null) {
                storeFile = resolvedKsFile
                storePassword = System.getenv("AUDRA_KEYSTORE_PASSWORD")
                    ?.takeIf { it.isNotBlank() }
                    ?: localKeystoreProps.getProperty("storePassword", "")
                keyAlias = System.getenv("AUDRA_KEY_ALIAS")
                    ?.takeIf { it.isNotBlank() }
                    ?: localKeystoreProps.getProperty("keyAlias", "audra")
                keyPassword = System.getenv("AUDRA_KEY_PASSWORD")
                    ?.takeIf { it.isNotBlank() }
                    ?: localKeystoreProps.getProperty("keyPassword", "")
                enableV1Signing = true
                enableV2Signing = true
                enableV3Signing = true
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            val releaseKs = signingConfigs.getByName("release")
            if (isReleaseBuild && System.getenv("CI").equals("true", ignoreCase = true) && releaseKs.storeFile == null) {
                throw GradleException(
                    "Permanent release signing keystore is required for CI releases so users can update in-place without uninstalling."
                )
            }
            signingConfig = if (releaseKs.storeFile != null) releaseKs else signingConfigs.getByName("debug")
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
        isCoreLibraryDesugaringEnabled = true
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

publishing {
    publications {
        create<MavenPublication>("audraApk") {
            groupId = "com.audra.music"
            artifactId = "audra-android"
            version = releaseVersionName

            artifact(layout.buildDirectory.file("outputs/apk/release/app-release.apk")) {
                extension = "apk"
            }

            pom {
                name.set("Audra")
                description.set(
                    "Audiophile Android music player with Local Hi-Res audio, YouTube Music streaming, synced LRCLIB lyrics, 10-band DSP EQ, Discord Rich Presence, Spotify link import, and Listen Together."
                )
                url.set("https://github.com/1nsayne/Audra")
            }
        }
    }

    repositories {
        maven {
            name = "GitHubPackages"
            url = uri("https://maven.pkg.github.com/1nsayne/Audra")
            credentials {
                username = System.getenv("GITHUB_ACTOR") ?: ""
                password = System.getenv("GITHUB_TOKEN") ?: ""
            }
        }
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.ui)
    implementation(libs.androidx.ui.graphics)
    implementation(libs.androidx.ui.tooling.preview)
    implementation(libs.androidx.material3)
    implementation(libs.androidx.material.icons.extended)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.coroutines.guava)

    // Media3 Audio Engine, NewPipeExtractor, Coil Album Art, Palette & DataStore
    coreLibraryDesugaring(libs.desugar.jdk.libs)
    implementation(libs.androidx.media3.exoplayer)
    implementation(libs.androidx.media3.exoplayer.hls)
    implementation(libs.androidx.media3.datasource.okhttp)
    implementation(libs.androidx.media3.session)
    implementation(libs.androidx.media3.common)
    implementation(libs.coil.compose)
    implementation(libs.coil.network.okhttp)
    implementation(libs.okhttp)
    implementation(libs.newpipe.extractor)
    implementation(libs.androidx.palette.ktx)
    implementation(libs.androidx.datastore.preferences)

    debugImplementation(libs.androidx.ui.tooling)
}
