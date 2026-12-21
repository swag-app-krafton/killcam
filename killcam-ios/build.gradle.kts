import org.jetbrains.kotlin.gradle.plugin.mpp.apple.XCFramework

plugins {
    alias(libs.plugins.kotlin.multiplatform)
}

// The iOS agent: the shared core plus what only a phone can do (bundle and device info, UserDefaults, the system log,
// screenshots, shake, the in-app window). It builds the XCFramework `KillcamKit`, which an app links only in its
// Killcam configurations; nothing in it names the app.
kotlin {
    explicitApi()
    val xcframework = XCFramework("KillcamKit")
    val frameworks = listOf(iosArm64(), iosSimulatorArm64())
    frameworks.forEach { target ->
        target.binaries.framework {
            baseName = "KillcamKit"
            binaryOption("bundleId", "com.krafton.killcam.KillcamKit")
            xcframework.add(this)
        }
    }
    sourceSets {
        iosMain.dependencies {
            implementation(project(":killcam-core"))
            implementation(libs.kotlinx.coroutines.core)
        }
        iosTest {
            // killcam-core's API contract suite, run here against the iOS agent.
            kotlin.srcDir(rootProject.layout.projectDirectory.dir("killcam-core/src/contractSuite/kotlin"))
        }
        iosTest.dependencies {
            implementation(kotlin("test"))
            implementation(libs.kotlinx.coroutines.test)
            implementation(libs.ktor.client.core)
            implementation(libs.ktor.client.cio)
        }
    }
}

// The simulator test process gets no environment, so the tests learn where the dashboard's files are from a generated
// constant (the source tree's copy). A built framework carries its own copy, read by `locateAssets`.
val generateTestPaths by tasks.registering {
    val assets = rootProject.layout.projectDirectory.dir("killcam-core/src/commonMain/resources").asFile.absolutePath
    val outDir = layout.buildDirectory.dir("generated/testPaths")
    inputs.property("assets", assets)
    outputs.dir(outDir)
    doLast {
        val file = outDir.get().file("com/krafton/killcam/ios/TestPaths.kt").asFile
        file.parentFile.mkdirs()
        file.writeText("package com.krafton.killcam.ios\n\ninternal const val TEST_ASSETS_DIR: String = \"$assets\"\n")
    }
}
kotlin.sourceSets.named("iosTest") { kotlin.srcDir(generateTestPaths) }

// Run the iOS tests on the device named by -Pkillcam.iosSimulatorDevice=<UDID> (the shared machine has several).
tasks.withType<org.jetbrains.kotlin.gradle.targets.native.tasks.KotlinNativeSimulatorTest>().configureEach {
    providers.gradleProperty("killcam.iosSimulatorDevice").orNull?.let { device.set(it) }
}
