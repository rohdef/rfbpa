import dk.rohdef.rfbpa.convention.configureCommon
import dk.rohdef.rfbpa.convention.kotest

plugins {
    kotlin("multiplatform")
    kotlin("plugin.serialization")
}

description = "Library for dealing with weeks and kotlinx.datetime"

configureCommon()
kotest()
kotlin {
    sourceSets {
        commonMain.dependencies {
            implementation(libs.kotlinxSerializationCore)
        }
        commonTest.dependencies {
            implementation(libs.kotlinxSerializationJson)
        }
    }
}
tasks.named<Test>("jvmTest") {
    useJUnitPlatform()
    filter {
        isFailOnNoMatchingTests = false
    }
}