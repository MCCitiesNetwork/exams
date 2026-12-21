plugins {
    id("com.gradleup.shadow")
}

// Every package the plugin shades is relocated here and nowhere else, so another plugin shipping
// a different version cannot clash. Add a package here when the plugin starts shading a new library.
val prefix = "com.minecraftcitiesnetwork.exams.libraries"

tasks.named<com.github.jengelman.gradle.plugins.shadow.tasks.ShadowJar>("shadowJar") {
    listOf(
        "org.spongepowered",
        "io.leangen.geantyref",
        "net.kyori.option",
        "org.yaml",
        "org.apache.ibatis",
        "org.sqlite",
        "com.minecraftcitiesnetwork.pluginInfrastructure",
    ).forEach {
        relocate(it, "$prefix.$it")
    }
}
