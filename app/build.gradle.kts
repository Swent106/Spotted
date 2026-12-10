plugins {
  alias(libs.plugins.androidApplication)
  alias(libs.plugins.kotlin.compose)
  // No Kotlin Android plugin: Kotlin is built into AGP 9.
  alias(libs.plugins.ktfmt)
  alias(libs.plugins.sonar)
  id("jacoco")
  id("com.google.gms.google-services")
}

// Replaces android { kotlinOptions { } }, which no longer exists with AGP 9's built-in Kotlin.
kotlin { compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) } }

android {
  namespace = "com.android.spotted"
  compileSdk = 37

  defaultConfig {
    applicationId = "com.android.spotted"
    minSdk = 28
    targetSdk = 34
    versionCode = 1
    versionName = "1.0"

    testInstrumentationRunner = "com.android.spotted.utils.FirebaseEmulatorTestRunner"
    vectorDrawables { useSupportLibrary = true }
  }

  // One debug key shared by the team and CI, so every debug APK has the SHA-1 registered in
  // Firebase and Google sign-in works on any device. Debug-only; never use it for a release.
  signingConfigs {
    getByName("debug") {
      storeFile = file("debug.keystore")
      storePassword = "android"
      keyAlias = "androiddebugkey"
      keyPassword = "android"
    }
  }

  buildTypes {
    release {
      isMinifyEnabled = false
      proguardFiles(
          getDefaultProguardFile("proguard-android-optimize.txt"),
          "proguard-rules.pro",
      )
    }

    debug {
      signingConfig = signingConfigs.getByName("debug")
      enableUnitTestCoverage = true
      enableAndroidTestCoverage = true
    }
  }

  testCoverage { jacocoVersion = "0.8.13" }

  buildFeatures { compose = true }

  compileOptions {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
  }

  packaging { resources { excludes += "/META-INF/{AL2.0,LGPL2.1}" } }

  testOptions {
    unitTests {
      isIncludeAndroidResources = true
      isReturnDefaultValues = true
    }
  }

  // Robolectric needs to be run only in debug. But its tests are placed in the shared source set
  // (test)
  // The next lines transfers the src/test/* from shared to the testDebug one
  //
  // This prevent errors from occurring during unit tests
  sourceSets.getByName("testDebug") {
    val test = sourceSets.getByName("test")

    java.directories.addAll(test.java.directories)
    kotlin.directories.addAll(test.kotlin.directories)
    res.directories.addAll(test.res.directories)
    resources.directories.addAll(test.resources.directories)
  }

  // Test helpers used by both the unit tests and the instrumented tests (e.g. fakes)
  listOf("testDebug", "androidTest").forEach { name ->
    sourceSets.getByName(name) {
      java.directories.add("src/sharedTest/java")
      kotlin.directories.add("src/sharedTest/java")
    }
  }

  sourceSets.getByName("test") {
    java.directories.clear()
    kotlin.directories.clear()
    res.directories.clear()
    resources.directories.clear()
  }
}

configurations.configureEach { exclude(group = "com.google.protobuf", module = "protobuf-lite") }

sonar {
  properties {
    property("sonar.projectKey", "Swent106_Spotted")
    property("sonar.projectName", "Spotted")
    property("sonar.organization", "swent106")
    property("sonar.host.url", "https://sonarcloud.io")
    // Comma-separated paths to the various directories containing the *.xml JUnit report files.
    // Each path may be absolute or relative to the project base directory.
    property(
        "sonar.junit.reportPaths",
        "${project.layout.buildDirectory.get()}/test-results/testDebugUnitTest/",
    )
    // Paths to xml files with Android Lint issues. If the main flavor is changed, this file will
    // have to be changed too.
    property(
        "sonar.androidLint.reportPaths",
        "${project.layout.buildDirectory.get()}/reports/lint-results-debug.xml",
    )
    // Paths to JaCoCo XML coverage report files.
    property(
        "sonar.coverage.jacoco.xmlReportPaths",
        "${project.layout.buildDirectory.get()}/reports/jacoco/jacocoTestReport/jacocoTestReport.xml",
    )
    // Exclude images and debug-only configuration from the analysis
    property(
        "sonar.exclusions",
        "**/*.webp, **/*.png, **/*.jpg, **/src/debug/**, **/MainActivity.kt",
    )
  }
}

// When a library is used both by robolectric and connected tests, use this function
fun DependencyHandlerScope.globalTestImplementation(dep: Any) {
  androidTestImplementation(dep)
  testImplementation(dep)
}

dependencies {
  implementation(libs.androidx.core.ktx)
  implementation(libs.androidx.appcompat)
  implementation(libs.firebase.auth)
  implementation(libs.image.labeling) // ML Kit, model bundled in the APK
  implementation(libs.material)
  implementation(libs.androidx.lifecycle.runtime.ktx)
  implementation(libs.androidx.navigation.compose)
  implementation("org.mockito:mockito-core:5.11.0")

  // ------------- Firebase ------------------
  implementation(platform("com.google.firebase:firebase-bom:35.2.0"))
  implementation("com.google.firebase:firebase-analytics")
  implementation("com.google.firebase:firebase-firestore")
  implementation("com.google.firebase:firebase-storage")
  // Gemini through Firebase AI Logic (smart location)
  implementation("com.google.firebase:firebase-ai")
  // firebase-ai only has it at runtime; its function calls use its JSON types. Same version as it
  implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.8.1")

  // ------------- Images ------------------
  implementation(libs.coil.compose)
  implementation(libs.osmdroid.android)

  // ------------- Location ------------------
  implementation(libs.play.services.location)

  // ------------- Jetpack Compose ------------------
  val composeBom = platform(libs.compose.bom)
  implementation(composeBom)
  globalTestImplementation(composeBom)

  implementation(libs.compose.ui)
  implementation(libs.compose.ui.graphics)
  // Material Design 3
  implementation(libs.compose.material3)
  // Integration with activities
  implementation(libs.compose.activity)
  // Integration with ViewModels
  implementation(libs.compose.viewmodel)
  implementation("androidx.lifecycle:lifecycle-runtime-compose:2.11.0")
  // Android Studio Preview support
  implementation(libs.compose.preview)
  debugImplementation(libs.compose.tooling)
  // UI Tests
  globalTestImplementation(libs.compose.test.junit)
  debugImplementation(libs.compose.test.manifest)

  // ------------- Tests ------------------
  testImplementation(libs.junit)
  testImplementation("org.mockito:mockito-core:5.11.0") // test-only: must not ship in the app
  globalTestImplementation(libs.androidx.junit)
  globalTestImplementation(libs.androidx.espresso.core)
  androidTestImplementation(libs.androidx.test.core)
  androidTestImplementation(libs.androidx.espresso.intents) // stubs the Photo Picker in the E2E
  androidTestImplementation(libs.androidx.test.runner)
  // androidTestImplementation(libs.androidx.tracing)
  implementation(libs.kotlinx.coroutines.play.services)
  implementation(libs.work.runtime) // sends queued sightings once online
  implementation(libs.datastore.preferences) // stores the settings (theme) on the device
  globalTestImplementation(libs.kotlinx.coroutines.test) // unit tests and instrumented tests
  // ----------       Mockito       ------------
  testImplementation("org.mockito.kotlin:mockito-kotlin:5.4.0")

  // --------- Kaspresso test framework ----------
  globalTestImplementation(libs.kaspresso)
  globalTestImplementation(libs.kaspresso.compose)

  // ----------       Robolectric     ------------
  testImplementation(libs.robolectric)
  globalTestImplementation(libs.work.testing)

  // ------------- Credentials ------------------
  implementation("androidx.credentials:credentials:1.3.0")
  implementation("androidx.credentials:credentials-play-services-auth:1.3.0")
  implementation("com.google.android.libraries.identity.googleid:googleid:1.1.1")
}

tasks.withType<Test> {
  // Configure Jacoco for each tests
  configure<JacocoTaskExtension> {
    isIncludeNoLocationClasses = true
    excludes = listOf("jdk.internal.*")
  }
}

tasks.register("jacocoTestReport", JacocoReport::class) {
  mustRunAfter("testDebugUnitTest", "connectedDebugAndroidTest")

  reports {
    xml.required = true
    html.required = true
  }

  val fileFilter =
      listOf(
          "**/R.class",
          "**/R$*.class",
          "**/BuildConfig.*",
          "**/Manifest*.*",
          "**/*Test*.*",
          "**/MainActivity*.*",
          "android/**/*.*",
      )

  // Compiled Kotlin classes moved with AGP 9's built-in Kotlin. Both the old and the new
  // locations are listed; only the one that exists after a clean build contributes.
  val classDirs =
      listOf(
              "tmp/kotlin-classes/debug",
              "intermediates/built_in_kotlinc/debug/compileDebugKotlin/classes",
              "intermediates/javac/debug/compileDebugJavaWithJavac/classes",
          )
          .map { dir -> fileTree(layout.buildDirectory.dir(dir)) { exclude(fileFilter) } }

  sourceDirectories.setFrom(
      files(
          "${project.layout.projectDirectory}/src/main/java",
          "${project.layout.projectDirectory}/src/main/kotlin",
      )
  )
  classDirectories.setFrom(classDirs)
  executionData.setFrom(
      fileTree(project.layout.buildDirectory.get()) {
        include("outputs/unit_test_code_coverage/debugUnitTest/*.exec")
        include("outputs/code_coverage/debugAndroidTest/connected/**/*.ec")
      }
  )
}
