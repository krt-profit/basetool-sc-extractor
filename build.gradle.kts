import org.jetbrains.compose.desktop.application.dsl.TargetFormat
import org.jetbrains.compose.desktop.application.tasks.AbstractJPackageTask

plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.compose)
}

group = "com.basetool"
version = (System.getenv("APP_VERSION") ?: findProperty("appVersion") as String?)
    ?.trim()?.removePrefix("v")?.takeIf { it.isNotEmpty() }
    ?: "1.0.0"

repositories {
    mavenCentral()
    google()
}

dependencies {
    implementation(libs.compose.ui)
    implementation(libs.compose.foundation)
    implementation(libs.compose.material3)
    implementation(libs.compose.resources)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.kotlinx.coroutines.swing)
    implementation(libs.onnxruntime)
    implementation(libs.sigstore)

    constraints {
        implementation(libs.android.annotation)
        implementation(libs.android.collection)
        implementation(libs.android.runtime)
        implementation(libs.android.lifecycle)
        implementation(libs.android.navigation)
        implementation(libs.jetbrains.annotations)
        implementation(libs.jetbrains.lifecycle)
        implementation(libs.jetbrains.savedstate)
        implementation(libs.atomicfu)
        implementation(libs.datetime)
        implementation(libs.jbr)
        implementation(libs.jspecify)
        testImplementation(libs.snakeyaml)
    }

    testImplementation(platform(libs.junit.bom))
    testImplementation(platform(libs.jackson.bom))
    testImplementation(kotlin("test"))
    testImplementation(libs.json.schema.validator)
}

val generateBuildInfo = tasks.register("generateBuildInfo") {
    val versionValue = project.version.toString()
    val outDir = layout.buildDirectory.dir("generated/buildinfo/kotlin")
    inputs.property("version", versionValue)
    outputs.dir(outDir)
    doLast {
        val file = outDir.get().asFile.resolve("com/basetool/bpextractor/BuildInfo.kt")
        file.parentFile.mkdirs()
        file.writeText(
            """
            |package com.basetool.bpextractor
            |
            |/** Generated from the project version (the release tag in CI). Do not edit. */
            |internal object BuildInfo {
            |    const val VERSION: String = "$versionValue"
            |}
            |
            """.trimMargin(),
        )
    }
}

val jdkVersion = 27

kotlin {
    jvmToolchain(jdkVersion)
    sourceSets.named("main") {
        kotlin.srcDir(generateBuildInfo)
    }
}

tasks.named("compileKotlin") {
    dependsOn(generateBuildInfo)
}

compose.resources {
    publicResClass = false
    packageOfResClass = "com.basetool.bpextractor.resources"
    generateResClass = always
}

tasks.test {
    useJUnitPlatform()
    testLogging {
        showStandardStreams = true
        exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL
    }
    jvmArgs("--enable-native-access=ALL-UNNAMED")
}

val ortNativeRoot = layout.buildDirectory.dir("ort-native")
val extractOrtNative = tasks.register<Sync>("extractOrtNative") {
    from({ configurations.runtimeClasspath.get().filter { it.name.startsWith("onnxruntime-") }.map { zipTree(it) } }) {
        include("ai/onnxruntime/native/win-x64/*.dll")
        eachFile { relativePath = RelativePath(true, "windows-x64", name) }
    }
    includeEmptyDirs = false
    into(ortNativeRoot)
}
tasks.matching { it.name == "prepareAppResources" }.configureEach {
    dependsOn(extractOrtNative)
}

compose.desktop {
    application {
        mainClass = "com.basetool.bpextractor.MainKt"

        javaHome = javaToolchains.launcherFor {
            languageVersion.set(JavaLanguageVersion.of(jdkVersion))
        }.get().metadata.installationPath.asFile.absolutePath

        jvmArgs += "--enable-native-access=ALL-UNNAMED"

        nativeDistributions {
            targetFormats(TargetFormat.Msi)

            packageName = "Basetool SC Extractor"
            packageVersion = project.version.toString().substringBefore('-').ifBlank { "1.0.0" }
            description = "Extracts Star Citizen data (blueprints from Game.log, refinery orders from screenshots) into JSON."
            vendor = "Basetool"
            copyright = "© 2026 Basetool. GPL-3.0-or-later. Unofficial Star Citizen fan tool, not affiliated with the Cloud Imperium group of companies. Star Citizen®, Roberts Space Industries® and Cloud Imperium® are registered trademarks of Cloud Imperium Rights LLC."

            modules("java.instrument", "jdk.unsupported", "java.net.http", "jdk.management")

            appResourcesRootDir.set(ortNativeRoot)

            windows {
                upgradeUuid = "530c8db7-fe35-4e3f-8ac4-1af9a611a0a6"

                menuGroup = "Basetool"
                menu = true
                shortcut = true
                dirChooser = true
                perUserInstall = true

                val icon = project.file("src/main/resources/app.ico")
                if (icon.exists()) {
                    iconFile.set(icon)
                }
            }
        }
    }
}

val emptyWixToolsetDir = layout.buildDirectory.dir("no-bundled-wix")
val createEmptyWixToolsetDir = tasks.register("createEmptyWixToolsetDir") {
    outputs.dir(emptyWixToolsetDir)
    doLast { emptyWixToolsetDir.get().asFile.mkdirs() }
}
tasks.withType<AbstractJPackageTask>().configureEach {
    dependsOn(createEmptyWixToolsetDir)
    wixToolsetDir.set(emptyWixToolsetDir)
}

tasks.matching { it.name == "packageMsi" || it.name == "packageReleaseMsi" }.configureEach {
    doFirst {
        val wixExe = System.getenv("PATH").orEmpty().split(File.pathSeparator)
            .filter { it.isNotBlank() }
            .map { File(it.trim('"'), "wix.exe") }
            .firstOrNull { it.isFile }
        val reported = wixExe?.let { exe ->
            runCatching {
                val process = ProcessBuilder(exe.absolutePath, "--version").redirectErrorStream(true).start()
                process.inputStream.bufferedReader().use { it.readText() }.also { process.waitFor() }
            }.getOrNull()?.lineSequence()?.firstOrNull()?.trim()
        }
        val major = reported?.substringBefore('.')?.toIntOrNull()
        if (major == null || major < 4) {
            val found = if (wixExe == null) "no wix.exe on PATH" else "$wixExe reports '${reported ?: "nothing"}'"
            throw GradleException(
                "The MSI needs WiX 4+ first on PATH ($found). Build it with .\\package-msi.ps1, which " +
                    "selects or bootstraps the pinned, checksum-verified WiX 7 - not with gradlew packageMsi.",
            )
        }
    }
}
