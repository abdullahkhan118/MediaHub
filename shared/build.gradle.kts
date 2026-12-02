import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlinMultiplatform)
    // Needed for Compose RESOURCES on iOS, not for Compose code (this module has none).
    // The plugin adds `syncComposeResourcesForIos` to the module that builds the framework.
    // It collects the resources of every dependency (:shared:ui's drawables and strings) and
    // copies them into the .app bundle under `compose-resources/`. Without the plugin here,
    // nothing is copied, and the first `painterResource` call crashes with MissingResourceException.
    alias(libs.plugins.composeMultiplatform)
    // Required companion of the plugin above (it fails to configure without it). It only
    // matters for modules that contain @Composable code, so it's a no-op here.
    alias(libs.plugins.composeCompiler)
}

kotlin {
    listOf(
        iosArm64(),
        iosSimulatorArm64()
    ).forEach { iosTarget ->
        iosTarget.binaries.framework {
            baseName = "Shared"
            isStatic = true
            export(project(":shared:presentation"))
            export(project(":shared:ui"))
        }
    }
    sourceSets {
        commonMain.dependencies {
            // put your Multiplatform dependencies here
            implementation(project(":shared:di"))
            api(project(":shared:ui"))
            api(project(":shared:presentation"))
        }
        commonTest.dependencies {
            implementation(libs.kotlin.test)
        }
    }
}