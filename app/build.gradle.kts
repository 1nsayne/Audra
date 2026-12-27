import java.io.File
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    `maven-publish`
}

val versionPropsFile = rootProject.file("version.properties")

fun loadVersionProps(file: File): Properties = Properties().apply {
    if (file.exists()) {
        file.inputStream().use { load(it) }
    }
}

fun computeSemVerCode(major: Int, minor: Int, patch: Int): Int =
    major * 10_000 + minor * 100 + patch

fun syncDesktopPackageVersion(rootDir: File, version: String) {
    val pkgFile = File(rootDir, "desktop/package.json")
    if (pkgFile.exists()) {
        val raw = pkgFile.readText(Charsets.UTF_8)
        val updated = raw.replaceFirst(Regex("(\"version\"\\s*:\\s*)\"[^\"]*\""), "\$1\"$version\"")
        if (updated != raw) {
            pkgFile.writeText(updated, Charsets.UTF_8)
        }
    }
    val lockFile = File(rootDir, "desktop/package-lock.json")
    if (lockFile.exists()) {
        val raw = lockFile.readText(Charsets.UTF_8)
        // Update top-level "version" and root packages[""].version (first 2 occurrences)
        var count = 0
        val updated = Regex("(\"version\"\\s*:\\s*)\"[^\"]*\"").replace(raw) { m ->
            if (count < 2) {
                count++
                "${m.groupValues[1]}\"$version\""
            } else {
                m.value
            }
        }
        if (updated != raw) {
            lockFile.writeText(updated, Charsets.UTF_8)
        }
    }
}

fun writeVersionPropsFile(
    file: File,
    major: Int,
    minor: Int,
    patch: Int,
    code: Int,
    channel: String,
    codename: String,
    dateIso: String
) {
    val cleanChannel = channel.trim().lowercase(Locale.US).ifBlank { "stable" }
    val cleanCodename = codename.trim()
    val cleanDate = dateIso.trim().ifBlank { LocalDate.now().toString() }
    val cleanVer = "$major.$minor.$patch"
    val content = buildString {
        appendLine("# ==============================================================================")
        appendLine("# Audra Version Configuration (Single Source of Truth)")
        appendLine("# ==============================================================================")
        appendLine("# Auto-bumped +1 patch on every commit/push via .githooks/pre-commit & CI.")
        appendLine("# Manual commands:")
        appendLine("#   node scripts/bump_version.mjs                       $cleanVer -> $major.$minor.${patch + 1}")
        appendLine("#   node scripts/bump_version.mjs --minor               $cleanVer -> $major.${minor + 1}.0")
        appendLine("#   node scripts/bump_version.mjs --major               $cleanVer -> ${major + 1}.0.0")
        appendLine("#   .\\gradlew.bat printVersion                          Show resolved metadata")
        appendLine("#   .\\gradlew.bat setChannel -Pchannel=stable|beta|dev  Switch release channel")
        appendLine("# ==============================================================================")
        appendLine()
        appendLine("# Semantic Version (SemVer -> v$cleanVer)")
        appendLine("VERSION_MAJOR=$major")
        appendLine("VERSION_MINOR=$minor")
        appendLine("VERSION_PATCH=$patch")
        appendLine()
        appendLine("# Android monotonic versionCode (synced to MAJOR*10000 + MINOR*100 + PATCH)")
        appendLine("VERSION_CODE=$code")
        appendLine()
        appendLine("# Release Channel: stable | beta | dev")
        appendLine("VERSION_CHANNEL=$cleanChannel")
        appendLine()
        appendLine("# Human-friendly release codename (shown in About, Settings & What's New)")
        appendLine("VERSION_CODENAME=$cleanCodename")
        appendLine()
        appendLine("# Release Date (ISO YYYY-MM-DD, auto-updated on version bumps)")
        appendLine("VERSION_DATE=$cleanDate")
    }
    file.writeText(content, Charsets.UTF_8)
    syncDesktopPackageVersion(file.parentFile ?: rootProject.projectDir, cleanVer)
}

fun resolveGitShortHash(workDir: File): String = runCatching {
    val proc = ProcessBuilder("git", "rev-parse", "--short", "HEAD")
        .directory(workDir)
        .redirectErrorStream(true)
        .start()
    val out = proc.inputStream.bufferedReader().readText().trim()
    if (proc.waitFor() == 0 && out.matches(Regex("^[0-9a-fA-F]{6,12}$"))) out else "local"
}.getOrDefault("local")

fun formatDisplayDate(isoDate: String): String = runCatching {
    val parsed = LocalDate.parse(isoDate.trim())
    parsed.format(DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.US))
}.getOrDefault(isoDate.trim())

fun escapeBuildConfigString(raw: String): String =
    "\"" + raw.replace("\\", "\\\\").replace("\"", "\\\"") + "\""

val versionProps = loadVersionProps(versionPropsFile)
var vMajor = versionProps.getProperty("VERSION_MAJOR")?.toIntOrNull() ?: 1
var vMinor = versionProps.getProperty("VERSION_MINOR")?.toIntOrNull() ?: 2
var vPatch = versionProps.getProperty("VERSION_PATCH")?.toIntOrNull() ?: 0
var vCode = versionProps.getProperty("VERSION_CODE")?.toIntOrNull() ?: computeSemVerCode(vMajor, vMinor, vPatch)
val vChannel = versionProps.getProperty("VERSION_CHANNEL")?.trim()?.lowercase(Locale.US)?.ifBlank { "stable" } ?: "stable"
val vCodename = versionProps.getProperty("VERSION_CODENAME")?.trim().orEmpty()
val vDateIso = versionProps.getProperty("VERSION_DATE")?.trim()?.ifBlank { LocalDate.now().toString() } ?: LocalDate.now().toString()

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
    vCode = maxOf(vCode + 1, computeSemVerCode(vMajor, vMinor, vPatch))
    writeVersionPropsFile(
        file = versionPropsFile,
        major = vMajor,
        minor = vMinor,
        patch = vPatch,
        code = vCode,
        channel = vChannel,
        codename = vCodename,
        dateIso = LocalDate.now().toString()
    )
    println(">>> Audra test build bumped version to $vMajor.$vMinor.$vPatch (versionCode=$vCode)")
}

val releaseVersionName: String =
    System.getenv("RELEASE_VERSION")?.removePrefix("v")?.takeIf { it.isNotBlank() }
        ?: "$vMajor.$vMinor.$vPatch"
val semVerVersionCode: Int = run {
    val parts = releaseVersionName.substringBefore('-').split(".")
    val maj = parts.getOrNull(0)?.toIntOrNull() ?: vMajor
    val min = parts.getOrNull(1)?.toIntOrNull() ?: vMinor
    val pat = parts.getOrNull(2)?.toIntOrNull() ?: vPatch
    computeSemVerCode(maj, min, pat)
}
val resolvedVersionCode: Int = maxOf(vCode, semVerVersionCode)
val resolvedGitCommit: String = resolveGitShortHash(rootProject.projectDir)
val resolvedDisplayDate: String = formatDisplayDate(vDateIso)

tasks.register("printVersion") {
    group = "versioning"
    description = "Print Audra's resolved version, channel, codename, date, and git commit."
    doLast {
        val channelLabel = vChannel.replaceFirstChar { it.uppercaseChar() }
        val codenamePart = if (vCodename.isNotBlank()) " \"$vCodename\"" else ""
        println("==========================================")
        println(" Audra v$releaseVersionName$codenamePart [$channelLabel]")
        println(" Build Code : $resolvedVersionCode")
        println(" Date       : $resolvedDisplayDate ($vDateIso)")
        println(" Git Commit : $resolvedGitCommit")
        println("==========================================")
    }
}

tasks.register("bumpPatch") {
    group = "versioning"
    description = "Bump VERSION_PATCH (e.g. 1.3.3 -> 1.3.4), sync VERSION_CODE, VERSION_DATE & Desktop package.json."
    doLast {
        val props = loadVersionProps(versionPropsFile)
        val maj = props.getProperty("VERSION_MAJOR")?.toIntOrNull() ?: 1
        val min = props.getProperty("VERSION_MINOR")?.toIntOrNull() ?: 2
        val nextPatch = (props.getProperty("VERSION_PATCH")?.toIntOrNull() ?: 0) + 1
        val prevCode = props.getProperty("VERSION_CODE")?.toIntOrNull() ?: 0
        val nextCode = maxOf(prevCode + 1, computeSemVerCode(maj, min, nextPatch))
        val nextChannel = (project.findProperty("channel") as? String)?.trim()?.ifBlank { null }
            ?: props.getProperty("VERSION_CHANNEL", "stable")
        val nextCodename = (project.findProperty("codename") as? String)?.trim()
            ?: props.getProperty("VERSION_CODENAME", "")
        val today = LocalDate.now().toString()
        writeVersionPropsFile(versionPropsFile, maj, min, nextPatch, nextCode, nextChannel, nextCodename, today)
        println(">>> Bumped patch -> v$maj.$min.$nextPatch (code=$nextCode, channel=$nextChannel, codename=\"$nextCodename\", date=$today)")
    }
}

tasks.register("bumpMinor") {
    group = "versioning"
    description = "Bump VERSION_MINOR (e.g. 1.3.4 -> 1.4.0), reset patch to 0, sync VERSION_CODE, VERSION_DATE & Desktop."
    doLast {
        val props = loadVersionProps(versionPropsFile)
        val maj = props.getProperty("VERSION_MAJOR")?.toIntOrNull() ?: 1
        val nextMinor = (props.getProperty("VERSION_MINOR")?.toIntOrNull() ?: 2) + 1
        val prevCode = props.getProperty("VERSION_CODE")?.toIntOrNull() ?: 0
        val nextCode = maxOf(prevCode + 1, computeSemVerCode(maj, nextMinor, 0))
        val nextChannel = (project.findProperty("channel") as? String)?.trim()?.ifBlank { null }
            ?: props.getProperty("VERSION_CHANNEL", "stable")
        val nextCodename = (project.findProperty("codename") as? String)?.trim()
            ?: props.getProperty("VERSION_CODENAME", "")
        val today = LocalDate.now().toString()
        writeVersionPropsFile(versionPropsFile, maj, nextMinor, 0, nextCode, nextChannel, nextCodename, today)
        println(">>> Bumped minor -> v$maj.$nextMinor.0 (code=$nextCode, channel=$nextChannel, codename=\"$nextCodename\", date=$today)")
    }
}

tasks.register("bumpMajor") {
    group = "versioning"
    description = "Bump VERSION_MAJOR (e.g. 1.3.4 -> 2.0.0), reset minor/patch to 0, sync VERSION_CODE, VERSION_DATE & Desktop."
    doLast {
        val props = loadVersionProps(versionPropsFile)
        val nextMajor = (props.getProperty("VERSION_MAJOR")?.toIntOrNull() ?: 1) + 1
        val prevCode = props.getProperty("VERSION_CODE")?.toIntOrNull() ?: 0
        val nextCode = maxOf(prevCode + 1, computeSemVerCode(nextMajor, 0, 0))
        val nextChannel = (project.findProperty("channel") as? String)?.trim()?.ifBlank { null }
            ?: props.getProperty("VERSION_CHANNEL", "stable")
        val nextCodename = (project.findProperty("codename") as? String)?.trim()
            ?: props.getProperty("VERSION_CODENAME", "")
        val today = LocalDate.now().toString()
        writeVersionPropsFile(versionPropsFile, nextMajor, 0, 0, nextCode, nextChannel, nextCodename, today)
        println(">>> Bumped major -> v$nextMajor.0.0 (code=$nextCode, channel=$nextChannel, codename=\"$nextCodename\", date=$today)")
    }
}

tasks.register("setChannel") {
    group = "versioning"
    description = "Switch VERSION_CHANNEL in version.properties (-Pchannel=stable|beta|dev)."
    doLast {
        val requested = (project.findProperty("channel") as? String)?.trim()?.lowercase(Locale.US)
        require(requested in setOf("stable", "beta", "dev")) {
            "Pass -Pchannel=stable, -Pchannel=beta, or -Pchannel=dev"
        }
        val props = loadVersionProps(versionPropsFile)
        val maj = props.getProperty("VERSION_MAJOR")?.toIntOrNull() ?: 1
        val min = props.getProperty("VERSION_MINOR")?.toIntOrNull() ?: 2
        val pat = props.getProperty("VERSION_PATCH")?.toIntOrNull() ?: 0
        val code = maxOf(props.getProperty("VERSION_CODE")?.toIntOrNull() ?: 0, computeSemVerCode(maj, min, pat))
        val codename = props.getProperty("VERSION_CODENAME", "")
        val dateIso = props.getProperty("VERSION_DATE", LocalDate.now().toString())
        writeVersionPropsFile(versionPropsFile, maj, min, pat, code, requested!!, codename, dateIso)
        println(">>> Updated VERSION_CHANNEL -> $requested")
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

        buildConfigField("String", "VERSION_CHANNEL", escapeBuildConfigString(vChannel))
        buildConfigField("String", "VERSION_CODENAME", escapeBuildConfigString(vCodename))
        buildConfigField("String", "VERSION_DATE", escapeBuildConfigString(vDateIso))
        buildConfigField("String", "VERSION_DATE_DISPLAY", escapeBuildConfigString(resolvedDisplayDate))
        buildConfigField("String", "GIT_COMMIT_HASH", escapeBuildConfigString(resolvedGitCommit))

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
    implementation(libs.play.services.code.scanner)

    debugImplementation(libs.androidx.ui.tooling)
}
