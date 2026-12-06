import java.util.Properties
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
  alias(libs.plugins.android.application)
  alias(libs.plugins.kotlin.compose)
  alias(libs.plugins.ksp)
  alias(libs.plugins.hilt)
}

// Release signing comes from key.properties (local) or the
// RELEASE_STORE_FILE / RELEASE_STORE_PASSWORD / RELEASE_KEY_ALIAS /
// RELEASE_KEY_PASSWORD environment variables (CI).
val keystorePropertiesText = providers.fileContents(
  rootProject.layout.projectDirectory.file("key.properties")
).asText.orNull

val keystoreProperties = Properties().apply {
  if (keystorePropertiesText != null) {
    load(keystorePropertiesText.reader())
  }
}

// Blank environment variables (CI without secrets configured) count as unset.
fun signingValue(envName: String, propertyName: String): String? =
  providers.environmentVariable(envName).orNull?.takeIf { it.isNotBlank() }
    ?: keystoreProperties.getProperty(propertyName)?.takeIf { it.isNotBlank() }

// Expand $ENV_VAR / ${ENV_VAR} references (e.g. $HOME in key.properties) so the
// keystore path resolves correctly on any machine.
fun expandEnvVars(value: String?): String? {
  if (value == null) return null
  val envPattern = Regex("""\$\{([^}]+)\}|\$([A-Za-z_][A-Za-z0-9_]*)""")
  return envPattern.replace(value) { match ->
    val varName = match.groupValues[1].ifEmpty { match.groupValues[2] }
    providers.environmentVariable(varName).orNull ?: match.value
  }
}

val releaseStoreFile: String? = expandEnvVars(
  signingValue("RELEASE_STORE_FILE", "storeFile")
)
val releaseStorePassword: String? = signingValue("RELEASE_STORE_PASSWORD", "storePassword")
val releaseKeyAlias: String? = signingValue("RELEASE_KEY_ALIAS", "keyAlias")
val releaseKeyPassword: String? = signingValue("RELEASE_KEY_PASSWORD", "keyPassword")

/** True only when a keystore file and every credential are present. */
val releaseStoreFileObj = releaseStoreFile?.let {
  rootProject.layout.projectDirectory.file(it).asFile
}
val hasReleaseKeystore = releaseStoreFileObj != null &&
  releaseStoreFileObj.isFile &&
  releaseStorePassword != null &&
  releaseKeyAlias != null &&
  releaseKeyPassword != null

val appVersionName = providers.gradleProperty("appVersionName").orNull
  ?.takeIf { it.isNotBlank() }
  ?: "7.0.0-kotlin"
val appVersionCode = providers.gradleProperty("appVersionCode").orNull
  ?.takeIf { it.isNotBlank() }
  ?.toInt()
  ?: 100

android {
  namespace = "com.alphabitlabs.termboard"
  // Compose BOM 2026.11.01 artifacts (1.13.0) require Android SDK 37.1+;
  // 37.2 is installed locally.
  compileSdk {
    version = release(37) {
      minorApiLevel = 2
    }
  }

  defaultConfig {
    applicationId = "com.alphabitlabs.termboard"
    minSdk = 28
    //noinspection EditedTargetSdkVersion
    targetSdk = 37
    versionCode = appVersionCode
    versionName = appVersionName

    testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    vectorDrawables { useSupportLibrary = true }
  }

  signingConfigs {
    // Only declare the config when every credential is available, so AGP never
    // validates an incomplete keystore.
    if (hasReleaseKeystore) {
      create("release") {
        storeFile = releaseStoreFileObj
        storePassword = releaseStorePassword
        keyAlias = releaseKeyAlias
        keyPassword = releaseKeyPassword
        enableV2Signing = true
        enableV3Signing = true
      }
    }
  }

  buildTypes {
    release {
      isMinifyEnabled = true
      isShrinkResources = true
      proguardFiles(
        getDefaultProguardFile("proguard-android-optimize.txt"),
        "proguard-rules.pro"
      )
      signingConfig = signingConfigs.getByName("debug")
      // Signed when a keystore is configured (the release workflow always supplies
      // one — your real key, or an ephemeral key when the secrets are missing);
      // otherwise the APK is left unsigned rather than shipped with the debug key.
      if (signingConfig == null) {
        logger.warn(
          "Termboard: no release keystore configured (key.properties or " +
            "RELEASE_STORE_FILE / RELEASE_STORE_PASSWORD / RELEASE_KEY_ALIAS / " +
            "RELEASE_KEY_PASSWORD). The release APK will be UNSIGNED."
        )
      }
    }
    debug {
      applicationIdSuffix = ".debug"
      isMinifyEnabled = false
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
    resources { excludes += "/META-INF/{AL2.0,LGPL2.1}" }
  }
  lint {
    abortOnError = false
    checkReleaseBuilds = false
  }
  testOptions {
    unitTests {
      isIncludeAndroidResources = true
      // android.jar methods return null/0 instead of throwing
      // "Method ... not mocked" in plain JVM tests.
      isReturnDefaultValues = true
    }
  }
}

kotlin {
  compilerOptions {
    jvmTarget.set(JvmTarget.JVM_17)
  }
}

ksp {
  arg("room.schemaLocation", "$projectDir/schemas")
  arg("room.incremental", "true")
}

dependencies {
  implementation(libs.androidx.core.ktx)
  implementation(libs.androidx.lifecycle.runtime.ktx)
  implementation(libs.androidx.lifecycle.viewmodel.compose)
  implementation(libs.androidx.lifecycle.runtime.compose)
  implementation(libs.androidx.activity.compose)
  implementation(platform(libs.androidx.compose.bom))
  implementation(libs.androidx.compose.ui)
  implementation(libs.androidx.compose.ui.graphics)
  implementation(libs.androidx.compose.material3)
  implementation(libs.androidx.compose.material.icons.core)
  implementation(libs.androidx.navigation.compose)
  implementation(libs.hilt.android)
  implementation(libs.hilt.navigation.compose)
  implementation(libs.datastore.preferences)
  implementation(libs.savedstate.ktx)
  implementation(libs.room.runtime)
  implementation(libs.room.ktx)
  implementation(libs.kotlinx.coroutines.android)
  implementation(libs.timber)
  ksp(libs.hilt.compiler)
  ksp(libs.room.compiler)
  // Force Hilt's annotation processor to use a kotlin-metadata-jvm that
  // understands Kotlin 2.5.0 metadata (Hilt 2.61 transitively pulls an older one).
  ksp(libs.kotlinMetadataJvm)

  implementation(libs.androidx.compose.ui.tooling.preview)
  debugImplementation(libs.androidx.compose.ui.tooling)

  testImplementation(libs.junit)
  testImplementation(libs.truth)
  testImplementation(libs.turbine)
  testImplementation(libs.mockk)
  testImplementation(libs.kotlinx.coroutines.test)

  androidTestImplementation(libs.androidx.junit)
  androidTestImplementation(libs.androidx.espresso.core)
  androidTestImplementation(platform(libs.androidx.compose.bom))
  androidTestImplementation(libs.androidx.compose.ui.test.junit4)
  androidTestImplementation(libs.hilt.android.testing)
  kspAndroidTest(libs.hilt.compiler)
  debugImplementation(libs.androidx.compose.ui.test.manifest)
}
