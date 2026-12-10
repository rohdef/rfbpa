import dk.rohdef.rfbpa.convention.configureCommon
import dk.rohdef.rfbpa.convention.kotest

plugins {
    kotlin("multiplatform")
    kotlin("plugin.serialization")
}

description = "Integration with MitHF"

repositories {
    mavenLocal()
    mavenCentral()
}

configureCommon()
kotest()
kotlin {
    sourceSets {
        commonMain.dependencies {
            implementation(project(":helperplanning"))
            implementation(project(":rfweeks"))
            implementation("io.github.kabirnayeem99:ktor2curl:3.0.1")

            implementation(libs.arrowKtCore)
            implementation(libs.kotlinxDateTime)

            implementation(libs.bundles.kotlinxSerializationJson)

            implementation(libs.ksoup)
            implementation(libs.rfjs)

            implementation(libs.bundles.ktorClient)
            implementation(libs.bundles.kotlinxSerializationJson)
        }
        commonTest.dependencies {
            implementation(libs.bundles.kotest)
        }

        jvmMain.dependencies {
            implementation("io.ktor:ktor-client-okhttp-jvm:3.5.0")
            implementation(libs.ksoup)
            implementation(libs.rfjs)
            implementation(libs.bundles.loggingJvm)
        }
    }
}
