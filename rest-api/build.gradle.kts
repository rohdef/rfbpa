plugins {
    kotlin("jvm")
    kotlin("plugin.serialization")
    id("com.adarshr.test-logger")
    alias(libs.plugins.ktor)

    application
}

description = "Web server for RF BPA"

application {
    applicationName = "rfbpa-web"
    mainClass = "dk.rohdef.rfbpa.web.MainKt"


    tasks.run.get().workingDir = rootProject.projectDir
}
tasks.getByName<Zip>("distZip") {
    archiveFileName.set("${archiveBaseName.get()}.${archiveExtension.get()}")
}
tasks.getByName<Tar>("distTar") {
    archiveFileName.set("${archiveBaseName.get()}.${archiveExtension.get()}")
}
tasks.withType<Test>().configureEach {
    useJUnitPlatform()
}
testlogger {
    theme = com.adarshr.gradle.testlogger.theme.ThemeType.MOCHA
}

repositories {
    mavenLocal()
    mavenCentral()
    gradlePluginPortal()
}

dependencies {
    implementation(project(":mithfclient"))
    implementation(project(":helperplanning"))
    implementation(project(":rfweeks"))

    implementation("io.ktor:ktor-client-okhttp-jvm:3.5.0")
    implementation("io.github.kabirnayeem99:ktor2curl:3.0.1")

    // Base functionality
    implementation(libs.kotlinxCoroutines)

    // Base types
    implementation(libs.arrowKtCore)
    implementation(libs.kotlinxDateTime)
    implementation("app.softwork:kotlinx-uuid-core:0.1.7")

    implementation(libs.bundles.loggingJvm)
    implementation(libs.bundles.kotlinxSerializationJson)
    implementation(libs.kotlinxSerializationYaml)
    implementation(libs.bundles.koin)

    implementation(libs.bundles.ktorClient)
    implementation("io.ktor:ktor-client-okhttp-jvm:3.5.0")

    implementation("io.ktor:ktor-server-core")
    implementation("io.ktor:ktor-server-config-yaml")
    implementation("io.ktor:ktor-server-cors")
    implementation("io.ktor:ktor-server-auth")
    implementation("io.ktor:ktor-server-auth-jwt")
    implementation("io.ktor:ktor-server-auto-head-response")
    implementation("io.ktor:ktor-server-call-logging")
    implementation("io.ktor:ktor-server-netty")
    implementation("io.ktor:ktor-server-resources")
    implementation("io.ktor:ktor-server-status-pages")

    implementation("io.ktor:ktor-server-content-negotiation")
    implementation("io.ktor:ktor-serialization-kotlinx-json")

    implementation("org.mnode.ical4j:ical4j:4.5.2")

    implementation(libs.bundles.persistence)

    // Test
    testImplementation(libs.bundles.kotest)
    testImplementation(libs.bundles.kotestJunit)

    testImplementation(libs.kotestKoin)
    testImplementation("io.ktor:ktor-server-test-host")
    testImplementation(libs.koinTest)
}

configurations.all {
    resolutionStrategy {
        force("io.netty:netty-transport-native-epoll:4.1.119.Final")
        force("io.netty:netty-transport-native-kqueue:4.1.119.Final")
        force("io.netty:netty-codec-http2:4.1.119.Final")
    }
}
