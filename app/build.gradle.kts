import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.play.publisher)
}

// The upload key for Google Play lives outside the project, described in keystore.properties
// (storeFile, storePassword, keyAlias, keyPassword; never committed). Without it a release build is
// signed with the debug key: good for trying it on a phone, not for Play.
val keystoreFile = rootProject.file("keystore.properties")
val keystore = Properties().apply { if (keystoreFile.exists()) keystoreFile.inputStream().use { load(it) } }


// Google Play: `./gradlew.bat :app:publishReleaseBundle` uploads the bundle with the release notes from src/main/play/
// straight to production (the key is the developer account's, the same as glyph-pet's; never committed).
play {
    serviceAccountCredentials.set(rootProject.file("play-service-account.json"))
    defaultToAppBundles.set(true)
    track.set("production")
    releaseStatus.set(com.github.triplet.gradle.androidpublisher.ReleaseStatus.COMPLETED)
}

android {
    namespace = "n7.fidgetwidgets"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "n7.fidgetwidgets"
        minSdk = 30
        targetSdk = 37
        versionCode = 19
        versionName = "1.15"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    signingConfigs {
        if (keystoreFile.exists()) create("upload") {
            storeFile = file(keystore.getProperty("storeFile"))
            storePassword = keystore.getProperty("storePassword")
            keyAlias = keystore.getProperty("keyAlias")
            keyPassword = keystore.getProperty("keyPassword")
        }
    }

    buildTypes {
        debug {
            // Signed with the upload key when it is here, like the release: a debug build then installs over a release build
            // on the owner's phone (one app, not two side by side; until 30.11.2026 -Plab made a ".lab" copy for this).
            if (keystoreFile.exists()) signingConfig = signingConfigs.getByName("upload")
        }
        release {
            signingConfig = if (keystoreFile.exists()) signingConfigs.getByName("upload") else signingConfigs.getByName("debug")
            optimization {
                enable = true
                packageScope = setOf("androidx.**", "kotlin.**", "kotlinx.**")
            }
        }
    }
    // -Plab also adds the trial widgets (src/lab, 29.11.2026) to the debug build; release and plain debug never see them.
    // -PlabParts=core,a limits it to some parts, so one part can be compiled while another is half-written.
    if (project.hasProperty("lab")) {
        val parts = (project.findProperty("labParts") as String?)?.split(",")?.map { it.trim() }
            ?: listOf("core", "a", "b", "c", "d", "e")
        sourceSets.getByName("debug") {
            manifest.srcFile("src/lab/AndroidManifest.xml")
            parts.forEach { part ->
                java.srcDir("src/lab/$part/java")
                kotlin.srcDir("src/lab/$part/java")
                res.srcDir("src/lab/$part/res")
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
}

dependencies {
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.core.ktx)
    implementation(libs.material)
    implementation(libs.remote.core)
    implementation(libs.remote.creation.core)
    implementation(libs.remote.creation)
    implementation(libs.remote.player.core)
    implementation(libs.remote.player.view)
    // the one purchase, "Supporter" (Supporter.kt), the same as in the other n7 apps
    implementation("com.android.billingclient:billing:9.1.0")
    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
}