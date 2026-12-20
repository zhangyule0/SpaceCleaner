import java.util.Properties

plugins {
  alias(libs.plugins.android.application)
  alias(libs.plugins.compose.compiler)
}

android {
  namespace = "com.zyl.spacecleaner"
  compileSdk = 36

  androidResources {
    // 仅保留中文和英文资源，进一步压缩 APK 体积
    localeFilters += listOf("zh", "en")
  }

  defaultConfig {
    applicationId = "com.zyl.spacecleaner"
    minSdk = 26
    targetSdk = 36
    versionCode = 2
    versionName = "1.1.0"
  }

  val signingProperties = Properties().apply {
    val propertiesFile = rootProject.file("keystore.properties")
    if (propertiesFile.isFile) propertiesFile.inputStream().use { load(it) }
  }
  fun signingValue(property: String, variable: String): String? =
    signingProperties.getProperty(property)?.takeIf { it.isNotBlank() }
      ?: providers.environmentVariable(variable).orNull?.takeIf { it.isNotBlank() }

  val releaseStore = signingValue("storeFile", "KEYSTORE_FILE")?.let { rootProject.file(it) }
  val releaseStorePassword = signingValue("storePassword", "KEYSTORE_PASSWORD")
  val releaseKeyAlias = signingValue("keyAlias", "KEY_ALIAS")
  val releaseKeyPassword = signingValue("keyPassword", "KEY_PASSWORD")

  if (releaseStore?.isFile == true && releaseStorePassword != null &&
    releaseKeyAlias != null && releaseKeyPassword != null
  ) {
    signingConfigs.create("release") {
      storeFile = releaseStore
      storePassword = releaseStorePassword
      keyAlias = releaseKeyAlias
      keyPassword = releaseKeyPassword
    }
  }

  buildTypes {
    release {
      isMinifyEnabled = true
      isShrinkResources = true
      proguardFiles(
        getDefaultProguardFile("proguard-android-optimize.txt"),
        "proguard-rules.pro",
      )
      signingConfigs.findByName("release")?.let { signingConfig = it }
    }
    debug {
      isMinifyEnabled = false
    }
  }

  compileOptions {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
  }

  buildFeatures {
    compose = true
    aidl = false
    buildConfig = false
    shaders = false
  }

  packaging {
    resources {
      excludes += listOf(
        "/META-INF/{AL2.0,LGPL2.1}",
        "/META-INF/DEPENDENCIES",
        "/META-INF/LICENSE*",
        "/META-INF/NOTICE*",
        "/META-INF/*.kotlin_module",
        "DebugProbesKt.bin",
      )
    }
  }
}

kotlin {
  jvmToolchain(17)
}

dependencies {
  val composeBom = platform(libs.androidx.compose.bom)
  implementation(composeBom)

  implementation(libs.androidx.core.ktx)
  implementation(libs.androidx.lifecycle.runtime.ktx)
  implementation(libs.androidx.activity.compose)
  implementation(libs.androidx.lifecycle.runtime.compose)
  implementation(libs.androidx.lifecycle.viewmodel.compose)

  implementation(libs.androidx.compose.ui)
  implementation(libs.androidx.compose.ui.tooling.preview)
  implementation(libs.androidx.compose.material3)

  debugImplementation(libs.androidx.compose.ui.tooling)

  testImplementation(libs.junit)
  testImplementation(libs.kotlinx.coroutines.test)
}
