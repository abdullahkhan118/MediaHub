import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlinMultiplatform)
    alias(libs.plugins.androidMultiplatformLibrary)
    // No Compose plugins here: presentation is UI-toolkit-free screen logic
    // (ViewModels, UiState, UiEvent) shared with iOS. Compose lives in :shared:ui.
}

kotlin {
    listOf(
        iosArm64(),
        iosSimulatorArm64()
    )
    android {
        namespace = "com.horux.mediahub.shared.presentation"
        compileSdk = libs.versions.android.compileSdk.get().toInt()
        minSdk = libs.versions.android.minSdk.get().toInt()
        compilerOptions {
            jvmTarget = JvmTarget.JVM_11
        }
        androidResources {
            enable = true
        }
        withHostTest {
            isIncludeAndroidResources = true
        }
        withDeviceTestBuilder {
            sourceSetTreeName = "test"
        }.configure {
            instrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        }
    }
    sourceSets {
        androidMain.dependencies {

        }
        commonMain.dependencies {
            // Brings domain's models/use cases AND, transitively, kotlinx-coroutines-core
            // (domain declares it as `api`), so Flow/StateFlow need no separate line here.
            api(project(":shared:domain"))

            // The AndroidX ViewModel, usable from commonMain. JetBrains publishes the
            // multiplatform build under `org.jetbrains.androidx.lifecycle`. On the Android
            // target it resolves to Google's `androidx.lifecycle:lifecycle-viewmodel`, so
            // it's the SAME ViewModel class Android already knows. On iOS it's a
            // Kotlin/Native build, and `viewModelScope` runs on the main queue.
            //
            // `api`: LibraryViewModel's public supertype is ViewModel, so every consumer
            // (:shared:ui, androidApp, and the Shared framework's header) must see it.
            //
            // NOT the `-compose` variant: that one brings Compose, and presentation is
            // UI-toolkit-free because it's exported to iOS (see CLAUDE.md, 243 MB vs 23 MB).
            api(libs.androidx.lifecycle.viewmodel)
        }
        commonTest.dependencies {
            implementation(libs.kotlin.test)
            // runTest, virtual time, and Dispatchers.setMain: viewModelScope uses
            // Dispatchers.Main, which a JVM test doesn't have until a test replaces it.
            implementation(libs.kotlinx.coroutines.test)
        }
        getByName("androidDeviceTest").dependencies {
            implementation(libs.androidx.testRunner)
        }
    }
}
