import java.io.File
import java.time.ZoneOffset
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter

// The version name is read from the repository's package.json, the one place it is set.
val appVersionName: String = Regex(""""version"\s*:\s*"([^"]+)"""")
    .find(File(rootDir, "../package.json").readText())
    ?.groupValues?.get(1)
    ?: error("version not found in package.json")

// The version code is the build time in UTC as yyMMddHH plus the tens digit of the minute,
// the same scheme the Play listing already uses, so every build is above every earlier one.
val computedVersionCode: Int = ZonedDateTime.now(ZoneOffset.UTC)
    .format(DateTimeFormatter.ofPattern("yyMMddHHmm"))
    .dropLast(1)
    .toInt()

// Release builds are signed with the upload key named by these environment variables (set on
// the developer's machine and from secrets in CI). The keystore and its passwords never live
// in the repository. With none of them set, release builds come out unsigned; with only some
// set, the build stops, because a half-filled setup is a mistake.
val uploadKeyVariables = listOf(
    "BBH_UPLOAD_KEYSTORE",
    "BBH_UPLOAD_STORE_PASSWORD",
    "BBH_UPLOAD_KEY_ALIAS",
    "BBH_UPLOAD_KEY_PASSWORD",
)
val uploadKey: Map<String, String> = uploadKeyVariables
    .mapNotNull { name ->
        providers.environmentVariable(name).orNull?.takeIf { it.isNotEmpty() }?.let { name to it }
    }
    .toMap()
if (uploadKey.isNotEmpty() && uploadKey.size < uploadKeyVariables.size) {
    error("Release signing: missing ${(uploadKeyVariables - uploadKey.keys).joinToString()}")
}

// The bbh-api server release and benchmark builds talk to: `-Pbbh.server=production` only in the
// production workflow, staging everywhere else. Debug builds never use production, so checks on
// the emulator and the developer's phone never create accounts or reports there: staging, or
// with `-Pbbh.debugServer=local` the bbh-api running on this PC, which two emulators sync
// against (scripts/emulator.ps1 pair).
val apiServers = listOf("staging", "production")
val releaseApiServer: String = providers.gradleProperty("bbh.server").orNull ?: "staging"
require(releaseApiServer in apiServers) { "bbh.server is one of ${apiServers.joinToString()}, not $releaseApiServer" }
val debugApiServers = listOf("staging", "local")
val debugApiServer: String = providers.gradleProperty("bbh.debugServer").orNull ?: "staging"
require(debugApiServer in debugApiServers) { "bbh.debugServer is one of ${debugApiServers.joinToString()}, not $debugApiServer" }

// The hosts whose web links open the app, by server, as the manifest's link filter names them.
// Android checks each host's assetlinks.json; the production site answers on both of its names.
val linkHosts = mapOf(
    "staging" to mapOf("linkHost" to "staging.biblebyheart.app", "linkHostWww" to "staging.biblebyheart.app"),
    "production" to mapOf("linkHost" to "biblebyheart.app", "linkHostWww" to "www.biblebyheart.app"),
)

plugins {
    id("com.android.application")
}

android {
    namespace = "com.calmted.biblebyheart"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.CalmTed.bibleByHeart"
        minSdk = 26
        targetSdk = 36
        versionCode = computedVersionCode
        versionName = appVersionName
        // Device tests run on our own small JUnit runner (src/androidTest), not a library.
        testInstrumentationRunner = "com.calmted.biblebyheart.DeviceTestRunner"
    }

    if (uploadKey.isNotEmpty()) {
        signingConfigs {
            create("upload") {
                storeFile = File(uploadKey.getValue("BBH_UPLOAD_KEYSTORE"))
                    .also { require(it.isFile) { "Release signing: keystore not found at $it" } }
                storePassword = uploadKey.getValue("BBH_UPLOAD_STORE_PASSWORD")
                keyAlias = uploadKey.getValue("BBH_UPLOAD_KEY_ALIAS")
                keyPassword = uploadKey.getValue("BBH_UPLOAD_KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        // Its own package id, so a debug build sits beside the store build on a phone and never
        // touches the store build's data. Its name says "debug" (src/debug/res).
        debug {
            applicationIdSuffix = ".debug"
            buildConfigField("String", "API_SERVER", "\"$debugApiServer\"")
            manifestPlaceholders += linkHosts.getValue("staging")
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            buildConfigField("String", "API_SERVER", "\"$releaseApiServer\"")
            manifestPlaceholders += linkHosts.getValue(releaseApiServer)
            if (uploadKey.isNotEmpty()) signingConfig = signingConfigs.getByName("upload")
        }
        // A release build signed with the debug key, so speed is measured on the emulator
        // without the upload keystore.
        create("benchmark") {
            initWith(getByName("release"))
            signingConfig = signingConfigs.getByName("debug")
            matchingFallbacks += "release"
        }
    }

    buildFeatures {
        buildConfig = true
    }

    // The device tests read the iPhone app's backup from the shared fixtures at the repo root.
    // Both kinds of tests share the stand-ins in sharedTest, such as the sync server.
    sourceSets {
        getByName("androidTest") {
            assets.srcDir("../../fixtures")
            kotlin.srcDir("src/sharedTest/kotlin")
        }
        getByName("test") {
            kotlin.srcDir("src/sharedTest/kotlin")
        }
    }

    // The interface language is chosen inside the app, whatever the phone's language, so the
    // store delivers every language's strings to every phone, never only the phone's.
    bundle {
        language {
            enableSplit = false
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }
}


dependencies {
    // Sign-in with Google only, used by account.GoogleSignIn alone. The second brings the sheet to
    // phones before Android 14, through Google Play services.
    implementation("androidx.credentials:credentials:1.6.0")
    implementation("androidx.credentials:credentials-play-services-auth:1.6.0")
    // 1.2 is built by a newer Kotlin than this build's compiler reads.
    implementation("com.google.android.libraries.identity.googleid:googleid:1.1.1")

    testImplementation("junit:junit:4.13.2")
    androidTestImplementation("junit:junit:4.13.2")
}
