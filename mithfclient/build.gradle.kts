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
        val commonMain by getting {
            dependencies {
                implementation(project(":helperplanning"))
                implementation(project(":rfweeks"))

                implementation(libs.arrowKtCore)
                implementation(libs.kotlinxDateTime)

                implementation(libs.bundles.kotlinxSerializationJson)

                implementation(libs.ksoup)
                implementation(libs.rfjs)

                implementation(libs.bundles.ktorClient)
                implementation(libs.bundles.kotlinxSerializationJson)
            }
        }
        val commonTest by getting {
            dependencies {
                implementation(libs.bundles.kotest)
            }
        }

        val jvmMain by getting {
            dependencies {
                implementation(libs.ksoup)
                implementation(libs.rfjs)
                implementation(libs.bundles.loggingJvm)
            }
        }
        val jvmTest by getting
    }
}
