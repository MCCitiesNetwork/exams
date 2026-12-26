import java.net.URI
import java.security.MessageDigest
import java.util.HexFormat
import me.drownek.plugwright.local.LocalEnvironmentSpec
import me.drownek.plugwright.local.LocalMode
import java.util.concurrent.TimeUnit

plugins {
    `java-library`
    id("exams-conventions")
    id("com.gradleup.shadow")
    id("exams-shared-relocation")
    alias(libs.plugins.run.paper)
    alias(libs.plugins.plugwright)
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
    // The economy providers and the rewards are tested against stand-ins for these.
    testImplementation(libs.vault.api) { isTransitive = false }
    testImplementation(libs.treasury.api) { isTransitive = false }
    testImplementation(libs.luckperms.api)
    // Provided by the server at runtime; see core/build.gradle.kts.
    testRuntimeOnly(libs.sqlite.jdbc)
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

// ---- Live-server tests ----
// ./gradlew plugwrightTest -PacceptMinecraftEula=true. A separate task: never wired into test, check or
// build. See src/test/e2e/README.md. Every version is in gradle/libs.versions.toml under e2e- names.
//
// Plugwright accepts the Minecraft EULA by default. Only the person running the tests may, so the
// value comes from their -PacceptMinecraftEula, and the server tasks refuse to start without it.
val acceptMinecraftEula = providers.gradleProperty("acceptMinecraftEula").map(String::toBoolean).orElse(false)
val e2eDirectory = layout.projectDirectory.dir("src/test/e2e")
val e2eFixtures = e2eDirectory.dir("fixtures")

/** A jar the test servers need, fetched once and checked against its checksum. {@code file} is its name on the server. */
class E2eDownload(val file: String, val url: String, val sha256: String)

fun modrinth(project: String, version: String, file: String, sha256: String) =
    E2eDownload(file, "https://cdn.modrinth.com/data/$project/versions/$version/$file", sha256)

val e2ePluginJars = layout.buildDirectory.dir("e2e/plugins")
val vaultPlugin = E2eDownload("Vault.jar", "https://mediafilez.forgecdn.net/files/${libs.versions.e2e.vault.file.get()}/Vault.jar",
    libs.versions.e2e.vault.sha256.get())
val essentialsPlugin = modrinth("hXiIvTyT", libs.versions.e2e.essentials.file.get(),
    "EssentialsX-${libs.versions.e2e.essentials.asProvider().get()}.jar", libs.versions.e2e.essentials.sha256.get())
val luckPermsPlugin = modrinth("Vebnzrzj", libs.versions.e2e.luckperms.file.get(),
    "LuckPerms-Bukkit-${libs.versions.e2e.luckperms.asProvider().get()}.jar", libs.versions.e2e.luckperms.sha256.get())
val placeholderApiPlugin = modrinth("lKEzGugV", libs.versions.e2e.placeholderapi.file.get(),
    "PlaceholderAPI-${libs.versions.e2e.placeholderapi.asProvider().get()}.jar", libs.versions.e2e.placeholderapi.sha256.get())
val floodgatePlugin = E2eDownload("floodgate-spigot.jar", "https://download.geysermc.org/v2/projects/floodgate/versions/" +
    "${libs.versions.e2e.floodgate.asProvider().get()}/builds/${libs.versions.e2e.floodgate.build.get()}/downloads/spigot",
    libs.versions.e2e.floodgate.sha256.get())

/**
 * What every environment's server has: the EULA as the runner gave it, its settings, the probe and
 * the fixture exams, then the {@code plugins} and {@code extra} files of its own. In one call: each
 * writeFiles replaces the last.
 */
fun LocalEnvironmentSpec.e2eFiles(vararg plugins: E2eDownload, extra: LocalEnvironmentSpec.RunDirFileSpec.() -> Unit = {}) {
    acceptEula.set(acceptMinecraftEula)
    minecraftVersion.set(libs.versions.minecraft.get())
    writeFiles {
        file("server.properties", e2eFixtures.file("server/server.properties").asFile)
        file("plugins/ExamsProbe.jar", layout.buildDirectory.file("e2e/probe/ExamsProbe.jar").get().asFile)
        e2eFixtures.dir("exams").asFile.listFiles().orEmpty().sorted().forEach { exam ->
            file("plugins/Exams/exams/${exam.name}", exam)
        }
        for (plugin in plugins) {
            file("plugins/${plugin.file}", e2ePluginJars.get().file(plugin.file).asFile)
        }
        extra()
    }
}

// Treasury is not published: it comes from a built checkout of hibernia-economy that the person running the
// tests names, so the environment exists only then. Treasury starts only beside Business, ChestShop and
// TreasuryAPI of its own release, and they need a MariaDB, which Docker runs beside the server.
// A relative path is from the repository root, where the command is run.
val treasuryRelease = providers.gradleProperty("treasuryRelease").map { rootProject.file(it) }

/** The plugins of an economy release: the server's plugin name, and the checkout's module, which also names the jar. */
val economyPlugins = listOf(
    "Treasury" to "treasury",
    "Business" to "business",
    "ChestShop" to "chestshop",
    "TreasuryAPI" to "treasury-api-plugin",
)

/** One plugin's built jar in the checkout: the plain one, not the thin, sources or test-fixtures jars. */
fun economyJar(release: File, module: String): File {
    val jars = release.resolve("$module/build/libs").listFiles().orEmpty().filter {
        it.name.matches(Regex("${Regex.escape(module)}-\\d[^-]*(-SNAPSHOT)?\\.jar"))
    }
    return jars.singleOrNull() ?: throw GradleException(
        "Expected one $module jar in ${release.resolve("$module/build/libs")}, found ${jars.map { it.name }}. " +
            "Build hibernia-economy first.")
}
val e2eDatabasePort = 33967
val e2eDatabasePassword = "e2e-only"
val e2eDatabaseContainer = "exams-e2e-treasury-db"
val economyConfigs = layout.buildDirectory.dir("e2e/economy")

plugwright {
    testsDir.set(e2eDirectory)
    primaryEnvironment.set("vault")
    // vault takes longer than all the others together, so they run beside it. It measures ticks in
    // stress.spec.ts, late in its run, when they are done: two servers at once, not more.
    matrix {
        parallel.set(true)
        maxParallel.set(2)
    }
    // Each environment is one server, on ports of its own, apart from other projects' test servers.
    environments {
        // Vault through EssentialsX, with LuckPerms and PlaceholderAPI: the usual server.
        create("vault", LocalMode) {
            e2eFiles(vaultPlugin, essentialsPlugin, luckPermsPlugin, placeholderApiPlugin)
            port.set(25965)
            rconPort.set(25975)
        }
        // Only an economy: no LuckPerms, no PlaceholderAPI.
        create("bare", LocalMode) {
            e2eFiles(vaultPlugin, essentialsPlugin)
            port.set(25966)
            rconPort.set(25976)
        }
        // Floodgate installed: Java players still get the dialog.
        create("floodgate", LocalMode) {
            e2eFiles(vaultPlugin, essentialsPlugin, floodgatePlugin)
            port.set(25968)
            rconPort.set(25978)
        }
        // No economy at all: Exams turns itself off.
        create("noeconomy", LocalMode) {
            e2eFiles()
            port.set(25969)
            rconPort.set(25979)
        }
        // Vault, but nothing behind it: Exams turns itself off too.
        create("vaultonly", LocalMode) {
            e2eFiles(vaultPlugin)
            port.set(25970)
            rconPort.set(25980)
        }
        if (treasuryRelease.isPresent) {
            // Treasury beside Vault through EssentialsX, with LuckPerms and PlaceholderAPI: Treasury takes
            // the fees, and replaces EssentialsX as Vault's economy too.
            create("treasury", LocalMode) {
                e2eFiles(vaultPlugin, essentialsPlugin, luckPermsPlugin, placeholderApiPlugin) {
                    for ((name, module) in economyPlugins) {
                        file("plugins/$name.jar", economyJar(treasuryRelease.get(), module))
                    }
                    for (name in listOf("Treasury", "Business", "TreasuryAPI")) {
                        file("plugins/$name/config.yml", economyConfigs.get().file("$name/config.yml").asFile)
                    }
                }
                port.set(25967)
                rconPort.set(25977)
            }
        }
    }
}

// A test-only plugin that steers and reports what neither a bot nor the console can. Never shipped. Of
// Exams it compiles against exams-api alone, as another plugin would.
val e2eProbe: SourceSet by sourceSets.creating
dependencies {
    "e2eProbeCompileOnly"(libs.paper.api)
    "e2eProbeCompileOnly"(projects.api)
    "e2eProbeCompileOnly"(libs.treasury.api) { isTransitive = false }
    "e2eProbeCompileOnly"(libs.vault.api) { isTransitive = false }
}
val e2eProbeJar = tasks.register<Jar>("e2eProbeJar") {
    description = "Builds the live-server tests' probe plugin."
    archiveFileName = "ExamsProbe.jar"
    destinationDirectory = layout.buildDirectory.dir("e2e/probe")
    from(e2eProbe.output)
}

/** Copies a download to {@code target}, fetching it into the Gradle cache unless it is there with its checksum. */
fun pinnedDownload(download: E2eDownload, target: File) {
    fun digest(file: File) = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(file.readBytes()))
    val cache = gradle.gradleUserHomeDir.resolve("caches/exams-e2e/${download.file}")
    if (!cache.exists() || digest(cache) != download.sha256) {
        cache.parentFile.mkdirs()
        URI(download.url).toURL().openStream().use { input -> cache.outputStream().use { input.copyTo(it) } }
        check(digest(cache) == download.sha256) { "${download.url} does not match its checksum in gradle/libs.versions.toml" }
    }
    target.parentFile.mkdirs()
    cache.copyTo(target, overwrite = true)
}

// The Paper build Exams compiles against, which is not always the newest that plugwright would take, and
// the plugins the servers install.
val e2eServerJar = layout.buildDirectory.file("e2e/server.jar")
val e2eDownloads = tasks.register("e2eDownloads") {
    description = "Downloads the Paper build and the plugins the live-server tests run on."
    group = "verification"
    val minecraft = libs.versions.minecraft.get()
    val build = libs.versions.e2e.paper.build.get()
    val paperApi = libs.versions.paper.api.get()
    val sha256 = libs.versions.e2e.paper.sha256.get()
    doLast {
        check(paperApi.contains(".build.$build")) {
            "The live-server tests run on Paper $minecraft build $build, but paper-api = $paperApi. Update e2e-paper-build " +
                "and e2e-paper-sha256 in gradle/libs.versions.toml to the build Exams compiles against."
        }
        val jar = "paper-$minecraft-$build.jar"
        pinnedDownload(E2eDownload(jar, "https://fill-data.papermc.io/v1/objects/$sha256/$jar", sha256), e2eServerJar.get().asFile)
        for (plugin in listOf(vaultPlugin, essentialsPlugin, luckPermsPlugin, placeholderApiPlugin, floodgatePlugin)) {
            pinnedDownload(plugin, e2ePluginJars.get().file(plugin.file).asFile)
        }
    }
}

// The economy plugins' own configs, as their jars ship them, pointed at the test database. Only the
// connection is changed, so a new setting in a later release still reaches the test server.
val e2eEconomyConfigs = tasks.register("e2eEconomyConfigs") {
    description = "Writes the economy plugins' configs for the live-server tests' database."
    val release = treasuryRelease.orNull
    val target = economyConfigs.get().asFile
    onlyIf { release != null }
    doLast {
        val connection = mapOf(
            "host" to "127.0.0.1", "port" to "$e2eDatabasePort", "database" to "treasury",
            "username" to "root", "password" to e2eDatabasePassword,
        )
        val section = Regex("(?ms)^database:\\n.*?(?=^\\S)")
        for ((name, module) in economyPlugins.filter { it.first != "ChestShop" }) {
            val shipped = zipTree(economyJar(release!!, module)).matching { include("config.yml") }.singleFile.readText()
            val database = section.find(shipped) ?: throw GradleException("$name's config.yml has no database section")
            // The section's own keys only: two spaces in, so a nested username (Treasury's migrations) stays.
            val pointed = connection.entries.fold(database.value) { text, (key, value) ->
                text.replace(Regex("(?m)^  $key: .*$"), "  $key: $value")
            }
            var configured = shipped.replaceRange(database.range, pointed)
            if (name == "TreasuryAPI") {
                // TreasuryAPI will not start with its shipped secret. This one signs nothing outside the test.
                configured = configured.replace(Regex("(?m)^  jwt-secret: .*$"),
                    "  jwt-secret: base64:ZTJlLW9ubHktc2VjcmV0LWZvci1leGFtcy1saXZlLXNlcnZlci10ZXN0cy0xMjM0NTY3ODkw")
            }
            target.resolve("$name/config.yml").apply { parentFile.mkdirs() }.writeText(configured)
        }
    }
}

// Removes the database container when the build ends, however it ends: a finalizer is skipped when
// a task before it fails.
abstract class E2eDatabase : BuildService<E2eDatabase.Parameters>, AutoCloseable {
    interface Parameters : BuildServiceParameters {
        val container: Property<String>
    }

    override fun close() {
        try {
            val process = ProcessBuilder("docker", "rm", "-f", "-v", parameters.container.get())
                .redirectErrorStream(true).start()
            // Drained on its own thread: reading it here would wait for the end, so the limit could never fire.
            Thread { process.inputStream.readAllBytes() }.apply { isDaemon = true }.start()
            if (!process.waitFor(60, TimeUnit.SECONDS)) {
                process.destroyForcibly()
            }
        } catch (_: java.io.IOException) {
            // No docker, so there is no container to remove.
        }
    }
}

val e2eDatabase = gradle.sharedServices.registerIfAbsent("examsE2eDatabase", E2eDatabase::class) {
    parameters.container.set(e2eDatabaseContainer)
}

/** Runs docker with its output kept. The exit code is -1 when the time ran out. */
fun docker(timeoutSeconds: Long, vararg args: String): Pair<Int, String> {
    val process = try {
        ProcessBuilder(listOf("docker") + args).redirectErrorStream(true).start()
    } catch (_: java.io.IOException) {
        throw GradleException("docker is not on the PATH. The Treasury live-server tests run MariaDB in a container, so they need Docker.")
    }
    val output = StringBuffer()
    val reader = Thread { output.append(process.inputStream.bufferedReader().readText()) }.apply { isDaemon = true }
    reader.start()
    if (!process.waitFor(timeoutSeconds, TimeUnit.SECONDS)) {
        process.destroyForcibly()
        return -1 to output.toString()
    }
    reader.join(5000)
    return process.exitValue() to output.toString()
}

/** Tries {@code ready} once a second for up to {@code seconds}, and fails the build, saying what it waited for. */
fun waitFor(what: String, seconds: Int, ready: () -> Boolean) {
    val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(seconds.toLong())
    while (!ready()) {
        check(System.nanoTime() < deadline) { "gave up waiting $seconds seconds for $what" }
        Thread.sleep(1000)
    }
}

val e2eStartDatabase = tasks.register("e2eStartDatabase") {
    description = "Starts a throwaway MariaDB for the Treasury live-server tests."
    group = "verification"
    usesService(e2eDatabase)
    val image = "mariadb:${libs.versions.e2e.mariadb.get()}"
    doLast {
        // The service removes the container when the build ends; using it here creates it.
        e2eDatabase.get()
        docker(60, "rm", "-f", "-v", e2eDatabaseContainer)
        waitFor("the previous test database to go", 30) {
            val (listed, names) = docker(10, "ps", "-a", "--format", "{{.Names}}")
            listed == 0 && names.lines().none { it == e2eDatabaseContainer }
        }
        // In memory: a volume would outlive the container.
        val (started, output) = docker(300, "run", "-d", "--rm", "--name", e2eDatabaseContainer, "--tmpfs", "/var/lib/mysql",
            "-e", "MARIADB_ROOT_PASSWORD=$e2eDatabasePassword", "-e", "MARIADB_DATABASE=treasury",
            "-p", "127.0.0.1:$e2eDatabasePort:3306", image)
        check(started == 0) { "docker could not start $image:\n$output" }
        // Over TCP: while the image sets itself up its first server listens on a socket only.
        waitFor("the test database to answer", 120) {
            docker(10, "exec", e2eDatabaseContainer, "mariadb-admin", "ping", "-h127.0.0.1", "-uroot",
                "-p$e2eDatabasePassword", "--silent").first == 0
        }
    }
}

/** Runs one of src/test/e2e/scripts with node, from the folder its packages are installed in. */
fun Exec.e2eScript(script: String, vararg args: String) {
    workingDir(e2eDirectory)
    commandLine(listOf("node", "scripts/$script") + args)
}

// Every message of messages.yml asserted by some spec, across the environments that ran.
val checkE2eCoverage = tasks.register<Exec>("checkE2eCoverage") {
    description = "Fails if a message of messages.yml is neither asserted by a live spec nor listed as exempt."
    group = "verification"
    // Treasury exists only with -PtreasuryRelease; without it, its messages are not expected.
    e2eScript("check-coverage.mjs", *(if (treasuryRelease.isPresent) emptyArray() else arrayOf("--without=treasury")))
}

// Plugwright registers its tasks after this script has run.
afterEvaluate {
    // After its own environment's task, and after the matrix, which runs every environment itself.
    tasks.named("plugwrightTest") { finalizedBy(checkE2eCoverage) }
    plugwright.environments.names.forEach { environment ->
        val suffix = environment.replaceFirstChar(Char::titlecase)
        // What Exams logged that no spec asked for.
        val checkLog = tasks.register<Exec>("checkE2eLog$suffix") {
            description = "Fails if the $environment live-server run logged a warning or error no spec causes."
            group = "verification"
            e2eScript("check-log.mjs", environment)
        }
        tasks.named("plugwrightTest$suffix") { finalizedBy(checkLog) }
        tasks.named("plugwrightTest") { finalizedBy(checkLog) }
        tasks.named("plugwrightProvision$suffix") {
            dependsOn(e2eDownloads, e2eProbeJar)
            if (environment == "treasury") {
                // Treasury connects to its database as it starts, so the database is up before the server is.
                dependsOn(e2eEconomyConfigs, e2eStartDatabase)
            }
            mustRunAfter("plugwrightClean$suffix")
            val run = e2eDirectory.dir("generated/$environment/run").asFile
            val server = e2eServerJar.get().asFile
            val minecraft = libs.versions.minecraft.get()
            doFirst {
                // Plugwright takes the newest build Paper lists unless a server.jar for this version is there.
                server.copyTo(run.resolve("server.jar"), overwrite = true)
                run.resolve(".minecraft-version").writeText(minecraft)
                // Bots are opped by the specs that need it; the list is not carried from run to run.
                run.resolve("ops.json").delete()
                // Paper rolls the last run's latest.log into an archive as it starts.
                run.resolve("logs").deleteRecursively()
            }
        }
    }
}

// Checked once the task graph is known, so a run that cannot work stops before anything downloads.
gradle.taskGraph.whenReady {
    val serverTasks = allTasks.filter { it.project == project && (it.name.startsWith("plugwrightProvision") || it.name.startsWith("plugwrightRunServer")) }
    // The coverage of this run only: each environment's runner adds its own file.
    if (allTasks.any { it.project == project && it.name.startsWith("plugwrightTest") }) {
        e2eDirectory.dir("generated/coverage").asFile.deleteRecursively()
    }
    if (serverTasks.isNotEmpty() && !acceptMinecraftEula.get()) {
        throw GradleException(
            "The test servers need the Minecraft EULA (https://aka.ms/MinecraftEULA) accepted. " +
                "Pass -PacceptMinecraftEula=true to accept it for this run."
        )
    }
}
