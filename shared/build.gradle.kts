/*
 * Shared Kotlin Multiplatform module: every screen, the ViewModel, the parser and the Room
 * database live here and are compiled for Android (used by :app) and iOS (used by iosApp/).
 */
plugins {
  alias(libs.plugins.kotlin.multiplatform)
  alias(libs.plugins.android.kotlin.multiplatform.library)
  alias(libs.plugins.compose.multiplatform)
  alias(libs.plugins.kotlin.compose)
  alias(libs.plugins.google.devtools.ksp)
}

kotlin {
  android {
    namespace = "com.example.shared"
    compileSdk { version = release(36) { minorApiLevel = 1 } }
    minSdk = 24
    // Compose resources (fonts) need Android resources enabled in the KMP library plugin.
    androidResources { enable = true }
    compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_11) }
  }

  listOf(iosArm64(), iosSimulatorArm64()).forEach { target ->
    target.binaries.framework {
      baseName = "Shared"
      isStatic = true
    }
  }

  compilerOptions {
    // expect/actual classes (AppDatabaseConstructor) are still marked Beta.
    freeCompilerArgs.add("-Xexpect-actual-classes")
  }

  sourceSets {
    commonMain.dependencies {
      implementation(compose.runtime)
      implementation(compose.foundation)
      implementation(compose.ui)
      implementation(compose.components.resources)
      implementation(libs.jb.compose.material3)
      implementation(libs.jb.compose.material.icons.extended)
      implementation(libs.jb.lifecycle.viewmodel)
      implementation(libs.androidx.room.runtime)
      implementation(libs.kotlinx.coroutines.core)
    }
    androidMain.dependencies {
      implementation(libs.androidx.room.ktx)
      implementation(libs.androidx.activity.compose)
      implementation(libs.androidx.core.ktx)
      implementation(libs.kotlinx.coroutines.android)
    }
    iosMain.dependencies {
      implementation(libs.androidx.sqlite.bundled)
    }
  }
}

compose.resources {
  publicResClass = false
  packageOfResClass = "com.example.generated.resources"
  generateResClass = always
}

dependencies {
  // Room code generation for every target.
  add("kspAndroid", libs.androidx.room.compiler)
  add("kspIosArm64", libs.androidx.room.compiler)
  add("kspIosSimulatorArm64", libs.androidx.room.compiler)
}
