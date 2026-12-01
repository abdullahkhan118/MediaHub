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
        namespace = "com.horux.mediahub.shared.domain"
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
    }
    sourceSets {
        androidMain.dependencies {

        }
        commonMain.dependencies {
            // Domain's ENTIRE allowlist: the Kotlin stdlib (implicit) + coroutines. Nothing else.
            //
            // `api`, not `implementation`: `Flow` appears in domain's public signatures
            // (MediaRepository.observeItems(), the use cases). Anyone calling those needs
            // `Flow` on their compile classpath, so data and presentation get it transitively.
            // Same reasoning as Day 2's `export` needing `api`.
            //
            // It's a multiplatform artifact: Gradle picks the JVM, iosArm64 or iosSimulatorArm64
            // variant per target automatically (the variant matching from Day 2).
            api(libs.kotlinx.coroutines.core)
        }
        commonTest.dependencies {
            implementation(libs.kotlin.test)
            // runTest, virtual time, TestDispatchers. `implementation`: tests aren't anyone's API.
            implementation(libs.kotlinx.coroutines.test)
        }
    }
}

dependencies {

}