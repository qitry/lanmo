// Copyright 2026, LanMo contributors
// SPDX-License-Identifier: Apache-2.0

import org.jetbrains.compose.desktop.application.dsl.TargetFormat

plugins {
    kotlin("jvm")
    alias(libs.plugins.compose.multiplatform)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

val shared = project(":writer").layout.projectDirectory

kotlin {
    compilerOptions.jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    sourceSets.main {
        kotlin.srcDir(shared.dir("src/commonMain/kotlin"))
        kotlin.srcDir(shared.dir("src/jvmShared/kotlin"))
    }
}

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

dependencies {
    implementation(project(":mochi-compose"))
    implementation(project(":mochi-icons"))
    implementation(project(":mochi-ios"))
    implementation(project(":mochi-nothing"))
    implementation(project(":mochi-markdown"))
    implementation(compose.desktop.currentOs)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.kotlinx.collections.immutable)
    implementation(libs.jetbrains.markdown)
    implementation("org.jetbrains.compose.components:components-resources:${libs.versions.composeMultiplatform.get()}")
    implementation("org.jetbrains.compose.ui:ui-backhandler:${libs.versions.composeMultiplatform.get()}")
    testImplementation(libs.junit)
}

compose.resources {
    packageOfResClass = "com.qitry.lanmo.resources"
    customDirectory("main", provider { shared.dir("src/commonMain/composeResources") })
    generateResClass = always
}

composeCompiler {
    stabilityConfigurationFiles.add(rootProject.layout.projectDirectory.file("gradle/compose-stability.conf"))
}

compose.desktop {
    application {
        mainClass = "com.qitry.lanmo.MainKt"
        jvmArgs += listOf(
            "-Xms32m",
            "-Xmx256m",
            "-XX:+UseG1GC",
            "-Dcompose.scrolling.smooth.enabled=false",
        )
        nativeDistributions {
            targetFormats(TargetFormat.Deb)
            packageName = "LanMo"
            packageVersion = "1.3.0"
            modules("java.desktop", "java.instrument", "java.logging", "jdk.unsupported", "jdk.localedata")
        }
    }
}
