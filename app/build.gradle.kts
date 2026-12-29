// Build configuration for Memory (Phase 0: Setup).
// Keeps AI Studio signing configs intact while configuring offline-only rules,
// encrypted Room schema export, build-time licence generation, and the
// INTERNET permission guard on the merged manifest.
import com.android.build.api.artifact.SingleArtifact
import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.provider.ListProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputFile
import org.gradle.api.tasks.OutputDirectory
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import java.io.File

plugins {
  alias(libs.plugins.android.application)
  alias(libs.plugins.kotlin.compose)
  alias(libs.plugins.google.devtools.ksp)
  alias(libs.plugins.secrets)
  // Removed for Memory: no Firebase or cloud services are allowed.
  // alias(libs.plugins.google.services)
}

android {
  namespace = "com.example"
  compileSdk { version = release(37) { minorApiLevel = 0 } }

  defaultConfig {
    // Fixed package name required by the project specification.
    applicationId = "com.symbiux.memory"
    // Android 11 minimum, as specified.
    minSdk = 30
    targetSdk = 37
    versionCode = 9
    versionName = "1.0.0"

    testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

    // One APK containing both 64-bit and 32-bit ARM code. No split APKs.
    ndk {
      abiFilters += listOf("arm64-v8a", "armeabi-v7a")
    }
  }

  // Export Room database schemas into app/schemas/ so every future migration
  // can be verified with a migration test.
  ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
    arg("room.incremental", "true")
  }

  // Do not remove or modify these signingConfigs. They are necessary for building, installing,
  // and updating Android apps in AI Studio.
  signingConfigs {
    create("release") {
      val keystorePath = System.getenv("KEYSTORE_PATH") ?: "${rootDir}/my-upload-key.jks"
      storeFile = file(keystorePath)
      storePassword = System.getenv("STORE_PASSWORD")
      keyAlias = "upload"
      keyPassword = System.getenv("KEY_PASSWORD")
    }
    create("debugConfig") {
      storeFile = file("${rootDir}/debug.keystore")
      storePassword = "android"
      keyAlias = "androiddebugkey"
      keyPassword = "android"
    }
  }

  buildTypes {
    release {
      isCrunchPngs = false
      isMinifyEnabled = false
      proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
      // Do not remove or modify this signingConfig assignment. It is necessary for Android apps in
      // AI Studio.
      signingConfig = signingConfigs.getByName("release")
    }
    debug {
      // Do not remove or modify this signingConfig assignment. It is necessary for Android apps in
      // AI Studio.
      signingConfig = signingConfigs.getByName("debugConfig")
    }
  }
  compileOptions {
    sourceCompatibility = JavaVersion.VERSION_11
    targetCompatibility = JavaVersion.VERSION_11
  }
  buildFeatures {
    compose = true
    buildConfig = true
  }
  testOptions { unitTests { isIncludeAndroidResources = true } }
  dependenciesInfo {
    includeInApk = false
    includeInBundle = true
  }
}

// Configure the Secrets Gradle Plugin to use .env and .env.example files
// to match the convention used in Web projects.
secrets {
  propertiesFileName = ".env"
  defaultPropertiesFileName = ".env.example"
  ignoreList.add("FIREBASE_APPCHECK_DEBUG_TOKEN")
}

// Fails the build if android.permission.INTERNET appears anywhere in the merged manifest.
abstract class VerifyNoInternetPermissionTask : DefaultTask() {
  @get:InputFile
  @get:PathSensitive(PathSensitivity.NONE)
  abstract val mergedManifest: RegularFileProperty

  @get:Input
  abstract val variantName: Property<String>

  @TaskAction
  fun verify() {
    val manifestFile = mergedManifest.get().asFile
    if (!manifestFile.exists()) {
      throw GradleException("Merged manifest not found for variant '${variantName.get()}': ${manifestFile.path}")
    }
    val text = manifestFile.readText()
    val internetRegex = Regex("""<uses-permission[^>]*android:name\s*=\s*"android\.permission\.INTERNET"[^>]*>""")
    if (internetRegex.containsMatchIn(text)) {
      throw GradleException(
        "BUILD FAILED: android.permission.INTERNET was found in the merged manifest " +
          "for '${variantName.get()}'. Memory must stay strictly offline. " +
          "Remove the library or permission that added INTERNET."
      )
    }
  }
}

// Generates an offline JSON file listing open-source licences used by the app.
abstract class GenerateLicencesAssetTask : DefaultTask() {
  @get:Input
  abstract val dependenciesList: ListProperty<String>

  @get:Input
  abstract val appVersionName: Property<String>

  @get:OutputDirectory
  abstract val outputDir: DirectoryProperty

  private fun guessLicence(group: String): Pair<String, String> = when {
    group.startsWith("net.zetetic") ->
      "BSD 3-Clause License (SQLCipher Community Edition)" to
        "Copyright (c) ZETETIC LLC. Redistribution and use in source and binary forms, with or without modification, are permitted provided the BSD 3-Clause conditions are met."
    group.startsWith("com.google.android.gms") ->
      "Android Software Development Kit License" to
        "Licensed under the Google APIs / Android SDK Terms of Service for on-device Nearby Connections."
    group.startsWith("com.google.zxing") ->
      "Apache License 2.0" to
        "ZXing (QR code generation and scanning only). Licensed under the Apache License, Version 2.0."
    group.startsWith("org.bouncycastle") ->
      "MIT-style Bouncy Castle License" to
        "Bouncy Castle (used strictly for Argon2id PIN key derivation). Licensed under the Bouncy Castle License."
    group.startsWith("androidx.") || group.startsWith("org.jetbrains.") || group.startsWith("com.google.") ->
      "Apache License 2.0" to
        "Licensed under the Apache License, Version 2.0. You may obtain a copy of the License at http://www.apache.org/licenses/LICENSE-2.0."
    else ->
      "See upstream project licence" to
        "Bundled dependency included for offline operation."
  }

  private fun escapeJson(value: String): String =
    value
      .replace("\\", "\\\\")
      .replace("\"", "\\\"")
      .replace("\n", "\\n")
      .replace("\r", "")

  @TaskAction
  fun generate() {
    val targetDir = outputDir.get().asFile
    targetDir.mkdirs()
    val entries = mutableListOf<String>()

    // First entry: Memory itself under Apache License 2.0.
    entries += buildString {
      append("  {")
      append("\"name\":\"Memory\",")
      append("\"artifact\":\"com.symbiux.memory\",")
      append("\"version\":\"${escapeJson(appVersionName.get())}\",")
      append("\"licence\":\"Apache License 2.0\",")
      append("\"notice\":\"Memory is a private, offline Android gallery. Licensed under the Apache License, Version 2.0.\"")
      append("}")
    }
    // Bundled offline city index used for the Places album.
    entries += buildString {
      append("  {")
      append("\"name\":\"GeoNames\",")
      append("\"artifact\":\"geonames.org (offline city index)\",")
      append("\"version\":\"bundled\",")
      append("\"licence\":\"CC BY 4.0\",")
      append("\"notice\":\"City names derived from GeoNames (https://www.geonames.org), licensed under Creative Commons Attribution 4.0.\"")
      append("}")
    }
    // Bundled typography font family.
    entries += buildString {
      append("  {")
      append("\"name\":\"Manrope\",")
      append("\"artifact\":\"font: Manrope\",")
      append("\"version\":\"bundled\",")
      append("\"licence\":\"OFL 1.1\",")
      append("\"notice\":\"Manrope typeface by Mikhail Sharanda, licensed under the SIL Open Font License 1.1.\"")
      append("}")
    }

    dependenciesList.get()
      .distinct()
      .sorted()
      .forEach { coord ->
        val parts = coord.split(":")
        val group = parts.getOrNull(0) ?: coord
        val artifact = parts.getOrNull(1) ?: ""
        val version = parts.getOrNull(2) ?: ""
        val (licence, notice) = guessLicence(group)
        entries += buildString {
          append("  {")
          append("\"name\":\"${escapeJson(artifact.ifEmpty { coord })}\",")
          append("\"artifact\":\"${escapeJson("$group:$artifact")}\",")
          append("\"version\":\"${escapeJson(version)}\",")
          append("\"licence\":\"${escapeJson(licence)}\",")
          append("\"notice\":\"${escapeJson(notice)}\"")
          append("}")
        }
      }

    val json = "[\n" + entries.joinToString(",\n") + "\n]\n"
    File(targetDir, "licences.json").writeText(json)
  }
}

androidComponents {
  onVariants { variant ->
    val capName = variant.name.replaceFirstChar { it.uppercase() }

    // Wire the offline licence JSON generator into each variant's assets.
    val runtimeCoordsProvider = provider {
      val configName = "${variant.name}RuntimeClasspath"
      val config = configurations.findByName(configName) ?: return@provider emptyList<String>()
      config.incoming.resolutionResult.allComponents
        .mapNotNull { component ->
          val id = component.moduleVersion ?: return@mapNotNull null
          "${id.group}:${id.name}:${id.version}"
        }
        .filter { !it.startsWith("com.example:") && !it.startsWith("com.symbiux.memory:") }
        .distinct()
        .sorted()
    }

    val generateLicencesTask = tasks.register<GenerateLicencesAssetTask>("generate${capName}Licences") {
      dependenciesList.set(runtimeCoordsProvider)
      appVersionName.set(android.defaultConfig.versionName ?: "0.1.0-phase0")
      outputDir.set(layout.buildDirectory.dir("generated/licences/${variant.name}"))
    }
    variant.sources.assets?.addGeneratedSourceDirectory(
      generateLicencesTask,
      GenerateLicencesAssetTask::outputDir
    )

    // Wire the merged-manifest INTERNET guard for each variant.
    val verifyTask = tasks.register<VerifyNoInternetPermissionTask>("verify${capName}NoInternet") {
      mergedManifest.set(variant.artifacts.get(SingleArtifact.MERGED_MANIFEST))
      variantName.set(variant.name)
    }

    // Ensure assemble/bundle/package/unitTest tasks run the INTERNET guard.
    tasks.matching { task ->
      task.name == "assemble$capName" ||
        task.name == "bundle$capName" ||
        task.name == "package$capName" ||
        task.name == "test${capName}UnitTest"
    }.configureEach {
      dependsOn(verifyTask)
    }
  }
}

// Unused template libraries are commented out to keep Memory strictly offline and small.
dependencies {
  implementation(platform(libs.androidx.compose.bom))
  // Removed for Memory (offline only, no Firebase/network):
  // implementation(platform(libs.firebase.bom))
  // implementation(libs.firebase.ai)
  // implementation(libs.firebase.appcheck.recaptcha)
  // implementation(libs.firebase.appcheck.debug)
  // implementation(libs.retrofit)
  // implementation(libs.converter.moshi)
  // implementation(libs.okhttp)
  // implementation(libs.logging.interceptor)
  // implementation(libs.moshi.kotlin)

  implementation(libs.androidx.activity.compose)
  implementation(libs.androidx.compose.material.icons.core)
  implementation(libs.androidx.compose.material.icons.extended)
  implementation(libs.androidx.compose.material3)
  implementation(libs.androidx.compose.ui)
  implementation(libs.androidx.compose.ui.graphics)
  implementation(libs.androidx.compose.ui.tooling.preview)
  implementation(libs.androidx.core.ktx)
  implementation(libs.androidx.lifecycle.runtime.compose)
  implementation(libs.androidx.lifecycle.runtime.ktx)
  implementation(libs.androidx.lifecycle.viewmodel.compose)

  // Local encrypted database (Room + SQLCipher).
  implementation(libs.androidx.room.ktx)
  implementation(libs.androidx.room.runtime)
  implementation(libs.androidx.sqlite)
  implementation(libs.androidx.sqlite.ktx)
  implementation(libs.sqlcipher.android)

  // Cached thumbnails, GIF/HEIC, and video frame previews (Phase 1 Gallery).
  implementation(libs.coil.compose)
  implementation(libs.coil.video)
  implementation(libs.coil.gif)

  // Local video playback (Phase 1 Viewer).
  implementation(libs.androidx.media3.exoplayer)
  implementation(libs.androidx.media3.ui)

  // Daily background job for 60-day Trash expiration (Phase 2 Organize).
  implementation(libs.androidx.work.runtime.ktx)

  implementation(libs.kotlinx.coroutines.android)
  implementation(libs.kotlinx.coroutines.core)

  // Offline phone-to-phone sharing (Phase 3 Share).
  implementation(libs.play.services.nearby)

  // CameraX + ZXing (QR code generation and scanning only, Phase 3 Share).
  implementation(libs.androidx.camera.core)
  implementation(libs.androidx.camera.camera2)
  implementation(libs.androidx.camera.lifecycle)
  implementation(libs.androidx.camera.view)
  implementation(libs.zxing.core)

  // Argon2id key derivation only for PIN-protected Vault (Phase 4 Vault).
  implementation(libs.bouncycastle.prov)

  // Android BiometricPrompt for independent App Lock and Vault fingerprint auth.
  implementation(libs.androidx.biometric)

  testImplementation(libs.androidx.compose.ui.test.junit4)
  testImplementation(libs.androidx.core)
  testImplementation(libs.androidx.junit)
  testImplementation(libs.junit)
  testImplementation(libs.kotlinx.coroutines.test)
  testImplementation(libs.robolectric)
  androidTestImplementation(platform(libs.androidx.compose.bom))
  androidTestImplementation(libs.androidx.compose.ui.test.junit4)
  androidTestImplementation(libs.androidx.espresso.core)
  androidTestImplementation(libs.androidx.junit)
  androidTestImplementation(libs.androidx.runner)
  debugImplementation(libs.androidx.compose.ui.test.manifest)
  debugImplementation(libs.androidx.compose.ui.tooling)
  "ksp"(libs.androidx.room.compiler)
}
