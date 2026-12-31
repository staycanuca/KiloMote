import org.jetbrains.compose.desktop.application.dsl.TargetFormat

plugins {
    kotlin("jvm") version "2.0.21"
    id("org.jetbrains.kotlin.plugin.compose") version "2.0.21"
    id("org.jetbrains.compose") version "1.7.3"
}

group = "com.kilomote"
version = "2.0.0"

kotlin {
    jvmToolchain(17)
}

dependencies {
    implementation(compose.desktop.currentOs)
    implementation(compose.material3)
    implementation(compose.materialIconsExtended)
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-swing:1.9.0")
    implementation("org.json:json:20240303")

    testImplementation(kotlin("test"))
    testImplementation("junit:junit:4.13.2")
}

compose.desktop {
    application {
        mainClass = "com.kilomote.desktop.MainKt"

        nativeDistributions {
            targetFormats(TargetFormat.Msi, TargetFormat.Exe)
            packageName = "KiloMote"
            packageVersion = "2.0.0"
            description = "Remote control for LG webOS TVs"
            vendor = "KiloMote"
            copyright = "KiloMote contributors"
            includeAllModules = false

            windows {
                menuGroup = "KiloMote"
                upgradeUuid = "6c9f72a7-3b07-4a22-9b0b-5e7b2c1e8a41"
                shortcut = true
                dirChooser = true
                perUserInstall = true
                iconFile.set(project.file("src/main/resources/kilomote.ico"))
            }
        }
    }
}

tasks.test {
    useJUnit()
}

tasks.withType<JavaCompile>().configureEach {
    options.encoding = "UTF-8"
}
