import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

// Identity comes from gradle.properties so a rename is a single commit.
val appId = providers.gradleProperty("fileflow.appId").get()
val appName = providers.gradleProperty("fileflow.appName").get()

// One fixed key signs every build, so Android takes each new build as an
// update of the installed one instead of demanding an uninstall first. The key
// and its passwords stay off the repository: the key is a file on the machine
// that signs, and keystore.properties (ignored by git) holds its path and
// passwords. Without that file the build falls back to the standard debug key,
// which is what CI uses, since CI holds no key.
val keystoreProperties = Properties().apply {
    val file = rootProject.file("keystore.properties")
    if (file.exists()) file.inputStream().use { load(it) }
}
val signingKeyPath = keystoreProperties.getProperty("storeFile")

android {
    namespace = "com.engemaa.fileflow.app"
    compileSdk = 35

    // Apache MINA SSHD ships licence and dependency notes inside its jars, and three
    // of them carry the same path. None of it is needed at runtime; keeping one copy
    // would still be wrong, since the licences belong to the libraries, not to the app.
    packaging {
        resources {
            excludes += setOf(
                "META-INF/DEPENDENCIES",
                "META-INF/LICENSE",
                "META-INF/LICENSE.txt",
                "META-INF/NOTICE",
                "META-INF/NOTICE.txt",
            )
        }
    }

    defaultConfig {
        applicationId = appId
        minSdk = 26
        targetSdk = 35
        versionCode = 631
        // The simple edition is the same code with extras/ deleted, and it says so in its name:
        // two APKs with the same versionCode and the same name cannot be told apart on a phone.
        // The property is set only by the simple-edition workflow.
        versionName = "0.2.187" + if (providers.gradleProperty("fileflow.simpleEdition").isPresent) {
            "-simple"
        } else {
            ""
        }
        resValue("string", "app_name", appName)
    }

    signingConfigs {
        if (signingKeyPath != null) {
            create("stable") {
                storeFile = rootProject.file(signingKeyPath)
                storePassword = keystoreProperties.getProperty("storePassword")
                keyAlias = keystoreProperties.getProperty("keyAlias")
                keyPassword = keystoreProperties.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        debug {
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
            if (signingKeyPath != null) signingConfig = signingConfigs.getByName("stable")
        }
        release {
            isMinifyEnabled = false
            if (signingKeyPath != null) signingConfig = signingConfigs.getByName("stable")
        }
    }

    buildFeatures {
        compose = true
    }

    // The screen smoke tests below render real composables, which needs the app's
    // resources and a real Android runtime on the JVM.
    testOptions {
        // A failing test in CI says why in the run's own log: the message the assertion
        // wrote, not only its line. Without this a red run shows "AssertionError at
        // file:line" and the reason has to be guessed from a report nobody downloads.
        testOptions {
            unitTests.all { test ->
                test.testLogging {
                    events("failed")
                    exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL
                }
            }
        }
        unitTests {
            isIncludeAndroidResources = true
            // CI downloads the one Android runtime Robolectric needs and points this at it,
            // with offline mode on, so a test can never quietly fetch it again: the download
            // is a step of its own that fails loudly, instead of a flaky part of a test run.
            // The version is pinned in gradle/libs.versions.toml and the jar's name is
            // written down in .github/robolectric-android-all.txt.
            val dependencyDir = System.getenv("ROBOLECTRIC_DEPENDENCY_DIR")
            if (!dependencyDir.isNullOrBlank()) {
                all {
                    it.systemProperty("robolectric.offline", "true")
                    it.systemProperty("robolectric.dependency.dir", dependencyDir)
                }
            }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

// The screen smoke tests start a host activity that only the debug build declares, so
// they run in the debug variant. Every other test runs in both variants, as before.
tasks.withType<org.gradle.api.tasks.testing.Test>().configureEach {
    if (name.contains("Release", ignoreCase = true)) {
        filter { excludeTestsMatching("*ScreenSmokeTest") }
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}


dependencies {
    implementation(project(":feature:browser"))
    implementation(project(":core:model"))
    implementation(project(":core:storage"))
    implementation(project(":core:bin"))
    implementation(project(":core:secret"))
    implementation(project(":core:index"))
    implementation(project(":core:automation"))
    implementation(project(":core:storage-android"))
    implementation(project(":core:storage-filesystem"))

    // Present only in the full edition. The app reaches it through one reflective call, so the
    // simple edition - this repository with extras/ deleted - still builds and simply has no
    // extras to show.
    if (findProject(":extras") != null) {
        implementation(project(":extras"))
    }

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.extended)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.work.runtime.ktx)
    implementation(libs.sshd.core)
    implementation(libs.sshd.sftp)
    implementation(libs.eddsa)
    implementation(libs.kotlinx.coroutines.core)

    debugImplementation(libs.androidx.compose.ui.tooling)

    testImplementation(libs.junit)
    // A JVM Android runtime and a Compose test rule: enough to open a screen and see
    // whether it comes up, which is the class of fault a unit test cannot see.
    testImplementation("org.robolectric:robolectric:4.14.1")
    testImplementation("androidx.test:core:1.6.1")
    testImplementation(platform(libs.androidx.compose.bom))
    testImplementation("androidx.compose.ui:ui-test-junit4")
    // The host activity the Compose test rule starts. It is declared for the debug
    // build, which is the build the smoke tests run against.
    debugImplementation("androidx.compose.ui:ui-test-manifest")
    // The real org.json for unit tests: Android's is a stub that throws.
    testImplementation(libs.json)
    testImplementation(libs.kotlinx.coroutines.test)
}

// The SFTP client registers a java.nio FileSystemProvider through ServiceLoader, and in a
// unit test JVM that registration fails on a class cast inside sshd. Nothing in the tests
// uses sshd, so it is left off the test runtime: without this, Robolectric cannot open the
// font archive it needs to draw a screen, which is what the screenshot tests do.
configurations.matching { it.name.endsWith("UnitTestRuntimeClasspath") }.configureEach {
    exclude(group = "org.apache.sshd", module = "sshd-sftp")
}
