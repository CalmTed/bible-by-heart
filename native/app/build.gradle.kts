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
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
        }
        // A release build signed with the debug key, so speed is measured on the emulator
        // without the upload keystore.
        create("benchmark") {
            initWith(getByName("release"))
            signingConfig = signingConfigs.getByName("debug")
            matchingFallbacks += "release"
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }
}

