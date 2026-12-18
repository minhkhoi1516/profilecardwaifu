import java.nio.file.Files
import java.security.MessageDigest
import org.jetbrains.kotlin.gradle.ExperimentalWasmDsl
import org.jetbrains.kotlin.gradle.targets.js.webpack.KotlinWebpackConfig

plugins {
    alias(libs.plugins.kotlinMultiplatform)
    alias(libs.plugins.composeMultiplatform)
    alias(libs.plugins.composeCompiler)
}

kotlin {
    @OptIn(ExperimentalWasmDsl::class)
    wasmJs {
        outputModuleName = "composeApp"
        browser {
            val rootDirPath = project.rootDir.path
            val projectDirPath = project.projectDir.path
            commonWebpackConfig {
                outputFileName = "composeApp.js"
                devServer = (devServer ?: KotlinWebpackConfig.DevServer()).apply {
                    static = (static ?: mutableListOf()).apply {
                        add(rootDirPath)
                        add(projectDirPath)
                        project.rootDir.parentFile?.path?.let { add(it) }
                    }
                }
            }
            testTask {
                useKarma {
                    useChromeHeadless()
                }
            }
        }
        binaries.executable()
    }

    sourceSets {
        commonMain.dependencies {
            implementation(libs.compose.runtime)
            implementation(libs.compose.foundation)
            implementation(libs.compose.ui)
            implementation(libs.miuix.ui)
            implementation(libs.backdrop)
            implementation(libs.kyant.shapes)
            implementation(libs.kotlinx.coroutines.core)
        }
        commonTest.dependencies {
            implementation(kotlin("test"))
        }
        val wasmJsMain by getting {
            dependencies {
                implementation(libs.kotlinx.coroutines.core)
            }
        }
    }
}

// Binaryen also copies the JS imports into optimized/. A change inside js("…")
// can leave the Wasm binary identical, but Webpack must still see the new bridge.
val productionGlue = layout.buildDirectory.dir("compileSync/wasmJs/main/productionExecutable/kotlin")
tasks.matching { it.name == "compileProductionExecutableKotlinWasmJsOptimize" }.configureEach {
    inputs.files(productionGlue.map { it.asFileTree.matching { include("*.mjs") } })
        .withPropertyName("productionJsImports")
        .withPathSensitivity(PathSensitivity.RELATIVE)
}

tasks.register<Sync>("stageProductionWeb") {
    dependsOn("wasmJsBrowserDistribution")
    val distribution = layout.buildDirectory.dir("dist/wasmJs/productionExecutable")
    val startupManifest = distribution.map { it.file("startup-wasm.txt") }
    val stagedWeb = layout.buildDirectory.dir("web")
    inputs.file(startupManifest)
    from(distribution) {
        exclude("**/*.map", "startup-wasm.txt")
    }

    val repositoryRoot = rootProject.layout.projectDirectory.dir("..")
    from(repositoryRoot) {
        include("assets/**", "music/*.mp3", "js/lyrics/data/*.json", "favicon.ico", "manifest.webmanifest")
    }
    // The distribution has a bundled Alya avatar for standalone previews.
    // Use its copy when the same asset is also present in the repository root.
    duplicatesStrategy = DuplicatesStrategy.EXCLUDE
    into(stagedWeb)

    doLast {
        val output = stagedWeb.get().asFile
        val script = output.resolve("composeApp.js")
        val digest = MessageDigest.getInstance("SHA-256").digest(script.readBytes())
        val scriptHash = digest.take(10).joinToString("") { (it.toInt() and 0xff).toString(16).padStart(2, '0') }
        val hashedScript = "composeApp.$scriptHash.js"
        val wasm = startupManifest.get().asFile.readLines().filter { it.isNotBlank() }
        check(wasm.isNotEmpty() && wasm.all { asset ->
            asset.matches(Regex("[a-f0-9]{20}\\.wasm")) && output.resolve(asset).isFile
        }) { "Startup Wasm assets must exist with content-hashed names" }
        val preloadUrls = wasm.joinToString(", ") { asset -> "\"$asset\"" }
        val index = output.resolve("index.html")
        val html = index.readText()
        val scriptLink = """id="app-bundle" href="composeApp.js""""
        val wasmMarker = "/* WASM_STARTUP_PRELOADS */"
        check(scriptLink in html && wasmMarker in html) { "Missing startup asset placeholders in index.html" }
        Files.move(script.toPath(), output.resolve(hashedScript).toPath())
        index.writeText(html.replace(scriptLink, """id="app-bundle" href="$hashedScript"""")
            .replace(wasmMarker, preloadUrls))
    }
}
