import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlinMultiplatform)
}

kotlin {
    listOf(
        iosArm64(),
        iosSimulatorArm64()
    ).forEach { iosTarget ->
        iosTarget.binaries.framework {
            baseName = "Shared"
            isStatic = true
            export(project(":shared:domain"))
            export(project(":shared:presentation"))
        }
    }
    sourceSets {
        commonMain.dependencies {
            // put your Multiplatform dependencies here
            api(project(":shared:domain"))
            api(project(":shared:presentation"))
        }
        commonTest.dependencies {
            implementation(libs.kotlin.test)
        }
    }
}