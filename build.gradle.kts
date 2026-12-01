import org.jetbrains.kotlin.gradle.targets.js.webpack.KotlinWebpackConfig

plugins {
    kotlin("multiplatform") version "2.4.20"
}

group = "io.github.toni500github"
version = "1.0-SNAPSHOT"

repositories {
    mavenCentral()
}

// Reads content/**/index.toml, validates it, and writes JSON + images into
// build/generated/content-resources/content/ (task code lives in buildSrc/).
val generateContent by tasks.registering(GenerateContent::class) {
    contentDir.set(layout.projectDirectory.dir("content"))
    outputDir.set(layout.buildDirectory.dir("generated/content-resources"))
}

kotlin {
    jvmToolchain(17)
    js {
        browser {
            commonWebpackConfig {
                devServer =
                    (devServer ?: KotlinWebpackConfig.DevServer()).copy(
                        open = false,
                    )
            }
        }
        binaries.executable()
    }
    sourceSets {
        jsMain {
            // The generated "content/" folder is served next to index.html
            resources.srcDir(generateContent)
            dependencies {
                implementation("org.jetbrains.kotlinx:kotlinx-browser:0.5.0")
                implementation(npm("marked", "15.0.12"))
                implementation(npm("dompurify", "3.2.6"))
            }
        }
    }
}