plugins {
  id("com.android.application")
  id("org.jetbrains.kotlin.android")
}

android {
  namespace = "wavegen.android"
  compileSdk = 35

  defaultConfig {
    applicationId = "wavegen.android"
    minSdk = 26
    targetSdk = 35
    versionCode = 2
    versionName = "0.2.0"
  }

  buildTypes {
    release {
      isMinifyEnabled = false
      // signed with the debug key so the APK installs directly; use your own key for the Play Store
      signingConfig = signingConfigs.getByName("debug")
    }
  }

  compileOptions {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
  }
  kotlinOptions {
    jvmTarget = "17"
  }
}

dependencies {
  // Android ships org.json itself
  implementation(project(":wavecore")) {
    exclude(group = "org.json", module = "json")
  }
}
