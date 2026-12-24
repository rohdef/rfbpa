import dk.rohdef.rfbpa.convention.configureCommon
import dk.rohdef.rfbpa.convention.kotest

plugins {
    kotlin("multiplatform")
    kotlin("plugin.serialization")
}

description = "Models how a helper plan is represented"

configureCommon()
kotest()
kotlin {
    sourceSets {
        commonMain.dependencies {
            implementation(project(":rfweeks"))

            implementation(libs.bundles.kotlinxSerializationJson)
        }
        commonTest.dependencies {
            implementation(libs.kotlinxSerializationYaml)
            implementation(libs.bundles.kotest)

            // TODO convert to kotlin UUID when there is a solution for V5 (or V3 UUIDs)
            implementation("app.softwork:kotlinx-uuid-core:0.1.7")
        }

        jvmMain.dependencies {}
        jvmTest.dependencies {}
    }
}