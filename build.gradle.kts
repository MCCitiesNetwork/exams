plugins {
    java
    `maven-publish`
    id("com.gradleup.shadow") version "9.0.0-beta10"
    id("xyz.jpenilla.run-paper") version "2.3.1"
}


group = "com.minecraftcitiesnetwork"
version = "1.2.1"

val targetJavaVersion = 21

java.toolchain.languageVersion.set(JavaLanguageVersion.of(targetJavaVersion))

repositories {
    mavenCentral()
    maven {
        name = "sonatype-oss-snapshots"
        url = uri("https://oss.sonatype.org/content/repositories/snapshots/")
        mavenContent {
            snapshotsOnly()
        }
    }
    maven {
        url = uri("https://jitpack.io")
    }
    maven {
        url = uri("https://repo.aikar.co/content/groups/aikar/")
    }
    maven {
        url = uri("https://repo.papermc.io/repository/maven-public/")
    }
    maven {
        url = uri("https://repo.extendedclip.com/content/repositories/placeholderapi/")
    }
    maven {
        name = "opencollab"
        url = uri("https://repo.opencollab.dev/main/")
    }
}

dependencies {

    implementation("org.jetbrains:annotations:24.0.0")
    implementation("co.aikar:acf-paper:0.5.1-SNAPSHOT")

    implementation("com.google.inject:guice:7.0.0") {
        exclude("com.google.guava:guava")
    }

    implementation("com.google.inject.extensions:guice-assistedinject:7.0.0") {
        exclude("com.google.guava:guava")
    }

    compileOnly("io.papermc.paper:paper-api:1.21.8-R0.1-SNAPSHOT")

    compileOnly("me.clip:placeholderapi:2.11.6")

    compileOnly("com.github.MilkBowl:VaultAPI:1.7") {
        exclude("org.bukkit")
    }

    compileOnly("net.luckperms:api:5.4")

    // Optional: native Bedrock forms for players who join through Geyser/Floodgate.
    compileOnly("org.geysermc.floodgate:api:2.2.4-SNAPSHOT")

    testImplementation("org.junit.jupiter:junit-jupiter:5.10.1")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
    // Tests that touch Adventure or Bukkit types need the API on the test classpath.
    testImplementation("io.papermc.paper:paper-api:1.21.8-R0.1-SNAPSHOT")
}


tasks {
    runServer {
        // Configure the Minecraft version for our task.
        // This is the only required configuration besides applying the plugin.
        // Your plugin's jar (or shadowJar if present) will be used automatically.
        minecraftVersion("1.21.8")
        downloadPlugins {
            github("MilkBowl", "Vault", "1.7.3", "Vault.jar")
            url("https://download.luckperms.net/1596/bukkit/loader/LuckPerms-Bukkit-5.5.11.jar")
            github("EssentialsX", "Essentials", "2.21.2", "EssentialsX-2.21.2.jar")
        }
    }

    withType(JavaCompile::class) {
        options.release.set(targetJavaVersion)
        options.encoding = Charsets.UTF_8.name()
        options.isDeprecation = true
    }

    jar {
        dependsOn(shadowJar)
    }

    test {
        useJUnitPlatform()
    }


    processResources {
        duplicatesStrategy = DuplicatesStrategy.EXCLUDE
        filesMatching("plugin.yml") {
            expand("version" to project.version)
        }
    }

    shadowJar {
        mergeServiceFiles {
            path = "META-INF"
        }

        relocate("org.jetbrains.annotations", "com.minecraftcitiesnetwork.exams.shaded.annotations")

        relocate("co.aikar.commands", "com.minecraftcitiesnetwork.exams.shaded.commands")
        relocate("co.aikar.table", "com.minecraftcitiesnetwork.exams.shaded.table")
        relocate("co.aikar.locales", "com.minecraftcitiesnetwork.exams.shaded.locales")

        relocate("com.google.inject", "com.minecraftcitiesnetwork.exams.shaded.inject")
        relocate("javax.inject", "com.minecraftcitiesnetwork.exams.shaded.javax.inject")
        relocate("org.aopalliance", "com.minecraftcitiesnetwork.exams.shaded.aopalliance")


        relocate("org.checkerframework", "com.minecraftcitiesnetwork.exams.shaded.checkerframework")
        relocate("org.intellij.lang", "com.minecraftcitiesnetwork.exams.shaded.intellij")
    }
}

publishing {
    repositories {
        maven {
            name = "deploy"
            val snapshot = version.toString().endsWith("-SNAPSHOT")
            val defaultUrl = "https://maven.minecraftcitiesnetwork.com/" + if (snapshot) "snapshots" else "releases"
            url = uri(providers.gradleProperty("deployUrl").getOrElse(defaultUrl))
            credentials {
                username = providers.gradleProperty("deployUsername").orNull
                password = providers.gradleProperty("deployPassword").orNull
            }
        }
    }
    publications {
        create<MavenPublication>("maven") {
            artifactId = "exams"
            from(components["java"])
        }
    }
}
