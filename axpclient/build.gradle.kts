import dk.rohdef.rfbpa.convention.configureCommon
import dk.rohdef.rfbpa.convention.kotest

plugins {
    kotlin("multiplatform")
    kotlin("plugin.serialization")
}

description = "Integration with Handicapformidlingen"

configureCommon()
kotest()
kotlin {
    sourceSets {
        commonMain.dependencies {
            implementation(project(":helperplanning"))
            implementation(project(":rfweeks"))

            implementation(libs.bundles.kotlinxSerializationJson)

            implementation(libs.ktorClientCore)
        }
        commonTest.dependencies {
            implementation(libs.bundles.kotest)
        }

        jvmMain.dependencies {
            implementation(libs.rfjs)
            implementation(libs.ksoup)

            implementation(libs.ktorClientCio)
            implementation(libs.ktorClientLogging)
        }
    }
}
