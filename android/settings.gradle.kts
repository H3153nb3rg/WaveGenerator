pluginManagement {
  repositories {
    google()
    mavenCentral()
    gradlePluginPortal()
  }
}
plugins {
    id("org.gradle.toolchains.foojay-resolver-convention") version "0.10.0"
}

dependencyResolutionManagement {
  repositories {
    google()
    mavenCentral()
  }
}

rootProject.name = "WaveGenerator"
include(":app")

// The shared wave maths: the same module the desktop sketch is built from.
include(":wavecore")
project(":wavecore").projectDir = file("../wavecore")
