import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlinMultiplatform)
    alias(libs.plugins.androidMultiplatformLibrary)
}

kotlin {
    listOf(
        iosArm64(),
        iosSimulatorArm64()
    )
    android {
        namespace = "com.horux.mediahub.shared.di"
        compileSdk = libs.versions.android.compileSdk.get().toInt()
        minSdk = libs.versions.android.minSdk.get().toInt()
        compilerOptions {
            jvmTarget = JvmTarget.JVM_11
        }
        withHostTest {
            isIncludeAndroidResources = true
        }
    }
    sourceSets {
        androidMain.dependencies {
            // `androidContext()` inside a module definition, used to bind Android port
            // implementations (e.g. a StorageInfoProvider built from a Context).
            // `implementation`: androidPlatformModule's public type is still koin-core's `Module`,
            // so nothing from koin-android shows up in di's API. androidApp declares koin-android
            // itself for `startKoin { androidContext(...) }`.
            implementation(libs.koin.android)
        }
        commonMain.dependencies {
            api(project(":shared:presentation"))
            // `implementation`, NOT `api`: data stays off the compile classpath of anyone using
            // di (androidApp, the iOS umbrella), so only di can call data's factory functions.
            implementation(project(":shared:data"))

            // The BOM is a "platform": it adds no code, only version constraints for every
            // io.insert-koin artifact, so they can't drift apart. It's `api` because koin-core
            // is `api`: modules above di see koin-core without a version, and they need the
            // BOM's constraint in their own dependency graph to resolve it.
            // `project.dependencies.platform(...)`: inside the KMP `dependencies {}` block,
            // `platform()` comes from Gradle's DependencyHandler, which we reach via `project`.
            api(project.dependencies.platform(libs.koin.bom))

            // `api`, not `implementation`: di's public API is Koin types (`sharedModules: List<Module>`).
            // androidApp and the umbrella pass that list to startKoin, so they must compile
            // against `org.koin.core.module.Module`.
            // Koin is pure Kotlin Multiplatform: Gradle picks the JVM/Android, iosArm64 or
            // iosSimulatorArm64 variant per target (same variant matching as coroutines on Day 2).
            api(libs.koin.core)

            // `viewModelOf(::LibraryViewModel)` in the module definitions. `implementation`:
            // it's only used *inside* di. Callers get ViewModels via koinViewModel() (ui) or the
            // iOS facade, never this DSL.
            implementation(libs.koin.core.viewmodel)
        }
        commonTest.dependencies {
            implementation(libs.kotlin.test)
        }
    }
}

dependencies {

}