import java.io.FileInputStream
import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
    id("com.google.devtools.ksp")
    id("androidx.room")
}

val localKeystoreProperties = Properties().apply {
    val file = rootProject.file("keystore.properties")
    if (file.exists()) {
        FileInputStream(file).use { load(it) }
    }
}

fun releaseSecret(name: String): String? =
    providers.environmentVariable(name).orNull
        ?: providers.gradleProperty(name).orNull
        ?: localKeystoreProperties.getProperty(name)

val releaseStoreFile = releaseSecret("RELEASE_STORE_FILE")
val releaseStorePassword = releaseSecret("RELEASE_STORE_PASSWORD")
val releaseKeyAlias = releaseSecret("RELEASE_KEY_ALIAS")
val releaseKeyPassword = releaseSecret("RELEASE_KEY_PASSWORD")
val releaseSigningReady = listOf(
    releaseStoreFile,
    releaseStorePassword,
    releaseKeyAlias,
    releaseKeyPassword
).all { !it.isNullOrBlank() }

android {
    namespace = "com.personal.financemanager"
    compileSdk = 37

    defaultConfig {
        applicationId = "com.personal.financemanager"
        minSdk = 26
        targetSdk = 36
        versionCode = 27
        versionName = "2.6.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    signingConfigs {
        if (releaseSigningReady) {
            create("release") {
                storeFile = rootProject.file(releaseStoreFile!!)
                storePassword = releaseStorePassword
                keyAlias = releaseKeyAlias
                keyPassword = releaseKeyPassword
                enableV1Signing = true
                enableV2Signing = true
                enableV3Signing = true
                enableV4Signing = true
            }
        }
    }

    buildTypes {
        getByName("debug") {
            applicationIdSuffix = ".experimental"
            versionNameSuffix = "-test"
            isMinifyEnabled = false
        }
        getByName("release") {
            isDebuggable = false
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            if (releaseSigningReady) {
                signingConfig = signingConfigs.getByName("release")
            }
        }
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    lint {
        abortOnError = true
        checkReleaseBuilds = true
        warningsAsErrors = false
    }

    room {
        schemaDirectory("$projectDir/schemas")
    }

    testOptions {
        unitTests {
            // Robolectric screenshot tests render real resources (fonts, drawables).
            isIncludeAndroidResources = true
        }
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

dependencies {
    implementation("androidx.biometric:biometric:1.1.0")
    val composeBom = platform("androidx.compose:compose-bom:2026.06.01")
    implementation(composeBom)
    androidTestImplementation(composeBom)

    implementation("androidx.core:core-ktx:1.18.0")
    implementation("androidx.activity:activity-compose:1.12.4")
    implementation("androidx.fragment:fragment-ktx:1.9.0")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.10.0")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.10.0")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.10.0")

    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    debugImplementation("androidx.compose.ui:ui-tooling")

    implementation("net.zetetic:sqlcipher-android:4.19.0@aar")
    implementation("androidx.sqlite:sqlite:2.6.2")
    implementation("androidx.room:room-runtime:2.8.4")
    implementation("androidx.room:room-ktx:2.8.4")
    ksp("androidx.room:room-compiler:2.8.4")

    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.10.2")
    implementation("androidx.work:work-runtime:2.11.2")
    testImplementation("junit:junit:4.13.2")
    // Real org.json for sync wire tests; Android's unit-test stubs do not implement it.
    testImplementation("org.json:json:20250517")
    testImplementation(composeBom)
    testImplementation("androidx.compose.ui:ui-test-junit4")
    testImplementation("org.robolectric:robolectric:4.16")
    testImplementation("io.github.takahirom.roborazzi:roborazzi:1.75.0")
    testImplementation("io.github.takahirom.roborazzi:roborazzi-compose:1.75.0")
    testImplementation("androidx.test:core:1.7.0")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
    androidTestImplementation("androidx.test:core:1.7.0")
    androidTestImplementation("androidx.test.ext:junit:1.3.0")
    androidTestImplementation("androidx.test:runner:1.7.0")
}

// Screenshot tests are opt-in: ./gradlew :app:testDebugUnitTest -Pscreenshots=true
// PNGs are written to app/build/screenshots/.
tasks.withType<Test>().configureEach {
    systemProperty("screenshots", project.findProperty("screenshots")?.toString() ?: "false")
    systemProperty("screenshotDir", layout.buildDirectory.dir("screenshots").get().asFile.absolutePath)
    val largeHistoryReport = layout.buildDirectory.file("reports/large-history/$name.json")
    systemProperty("largeHistoryReport", largeHistoryReport.get().asFile.absolutePath)
    outputs.file(largeHistoryReport)
        .withPropertyName("largeHistoryBenchmarkReport")
    if (project.findProperty("screenshots") != "true" && project.findProperty("smsCorpus") == null) {
        // Timings must be measured in this execution, never restored from another run.
        outputs.doNotCacheIf("Measure current synthetic large-history timings") { true }
        outputs.upToDateWhen { false }
    }
    // Local accuracy report over a private SMS export; never committed (see SmsCorpusReportTest).
    systemProperty("smsCorpus", project.findProperty("smsCorpus")?.toString() ?: "")
    if (project.findProperty("screenshots") == "true") {
        systemProperty("roborazzi.test.record", "true")
    } else {
        // Keep regular CI runs fast: Robolectric would otherwise download its Android jar.
        filter.excludeTestsMatching("*AppScreenshotTest")
        filter.excludeTestsMatching("*SecurityScreensScreenshotTest")
        filter.excludeTestsMatching("*TransactionsScreenshotTest")
    }
    if (project.findProperty("smsCorpus") == null) {
        filter.excludeTestsMatching("*SmsCorpusReportTest")
    }
}
