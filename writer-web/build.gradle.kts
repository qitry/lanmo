// Copyright 2026, LanMo contributors
// SPDX-License-Identifier: Apache-2.0

import org.jetbrains.kotlin.gradle.ExperimentalWasmDsl

plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.compose.multiplatform)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

val repository = rootProject.layout.projectDirectory

val syncWriterSources by tasks.registering(Sync::class) {
    from(repository.dir("writer/src/commonMain/kotlin"))
    into(layout.buildDirectory.dir("shared/kotlin"))
    filteringCharset = "UTF-8"
}

val syncWebResources by tasks.registering(Sync::class) {
    from(repository.dir("mochi-icons/src/androidMain/assets"))
    from(repository.dir("writer/src/commonMain/composeResources/files/font")) { into("files/font") }
    from(repository.dir("writer/src/commonMain/composeResources/files/raw")) { into("files/raw") }
    from(layout.projectDirectory.dir("resources/font")) { into("font") }
    from(layout.projectDirectory.dir("resources/licenses")) { into("licenses") }
    into(layout.buildDirectory.dir("app/mochi-resources"))
}

kotlin {
    @OptIn(ExperimentalWasmDsl::class)
    wasmJs {
        browser {
            commonWebpackConfig { outputFileName = "lanmo.js" }
        }
        binaries.executable()
        compilations.named("main") {
            compileTaskProvider.configure { dependsOn(syncWriterSources) }
        }
    }
    sourceSets {
        all {
            languageSettings.optIn("androidx.compose.ui.ExperimentalComposeUiApi")
            languageSettings.optIn("androidx.compose.ui.InternalComposeUiApi")
            languageSettings.optIn("androidx.compose.foundation.ExperimentalFoundationApi")
            languageSettings.optIn("kotlin.js.ExperimentalWasmJsInterop")
        }
        val wasmJsMain by getting {
            kotlin.srcDir(layout.buildDirectory.dir("shared/kotlin"))
            resources.srcDir(layout.buildDirectory.dir("app"))
            dependencies {
                implementation(project(":web:mochi-compose"))
                implementation("org.jetbrains.kotlinx:kotlinx-browser:0.5.0")
                implementation("org.jetbrains.androidx.navigationevent:navigationevent-compose:1.1.0")
                implementation("org.jetbrains.compose.ui:ui-backhandler:${libs.versions.composeMultiplatform.get()}")
                implementation(libs.kotlinx.serialization.json)
                implementation(libs.kotlinx.collections.immutable)
                implementation(libs.jetbrains.markdown)
            }
        }
    }
}

tasks.named("wasmJsProcessResources") { dependsOn(syncWebResources) }
