plugins {
    `java-library`
    id("exams-conventions")
    id("com.gradleup.shadow")
    id("exams-shared-relocation")
    alias(libs.plugins.run.paper)
}

// The distributable is exams-paper-<version>.jar; the module directory name says nothing to an operator.
base {
    archivesName = "exams-paper"
}

repositories {
    maven {
        name = "jitpack"
        url = uri("https://jitpack.io")
        content { includeGroup("com.github.MilkBowl") }
    }
    maven {
        name = "paradaux-releases"
        url = uri("https://repo.paradaux.io/releases")
        content { includeGroup("io.paradaux") }
    }
    maven {
        name = "placeholderapi"
        url = uri("https://repo.extendedclip.com/content/repositories/placeholderapi/")
        content { includeGroup("me.clip") }
    }
    maven {
        name = "opencollab"
        url = uri("https://repo.opencollab.dev/main/")
        content { includeGroupByRegex("org\\.geysermc.*") }
    }
}

dependencies {
    api(projects.api)
    api(projects.core)
    compileOnlyApi(libs.paper.api)
    implementation(libs.configurate.yaml)
    implementation(libs.plugin.infrastructure)
    // Every integration is optional at runtime and provided by its own plugin.
    compileOnly(libs.vault.api) { isTransitive = false }
    compileOnly(libs.treasury.api) { isTransitive = false }
    compileOnly(libs.luckperms.api)
    compileOnly(libs.placeholderapi) { isTransitive = false }
    compileOnly(libs.floodgate.api)
    // Tests compile against Paper too: they build Adventure components and read Bukkit types.
    testImplementation(libs.paper.api)
}

tasks {
    build {
        dependsOn(shadowJar)
    }

    // The shaded jar takes the plain name, so the thin jar moves out of the way.
    jar {
        archiveClassifier = "unshaded"
    }

    shadowJar {
        archiveClassifier = ""
        // Relocations live in exams-shared-relocation.
        mergeServiceFiles()
        // sqlite-jdbc logs through slf4j-api, which Paper already provides: a second copy would clash with it.
        dependencies {
            exclude(dependency("org.slf4j:.*"))
        }
    }

    processResources {
        val projectVersion = version
        // Declared as an input so a version change re-expands the descriptor.
        inputs.property("version", projectVersion)
        filesMatching("paper-plugin.yml") {
            expand("version" to projectVersion)
        }
    }

    runServer {
        minecraftVersion(libs.versions.minecraft.get())
        runDirectory.set(rootProject.layout.projectDirectory.dir("run"))
    }
}
