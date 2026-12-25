plugins {
    `maven-publish`
    `java-library`
}

java {
    withSourcesJar()
}

publishing {
    repositories {
        maven {
            // The workflow passes the full URL, including /snapshots or /releases.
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
    afterEvaluate {
        publications.withType<MavenPublication> {
            pom {
                url.set("https://github.com/MCCitiesNetwork/Exams")
                developers {
                    developer {
                        id.set("md5sha256")
                        name.set("Andrew Wong")
                    }
                }
                scm {
                    connection.set("scm:git:git://github.com/MCCitiesNetwork/Exams.git")
                    developerConnection.set("scm:git:ssh://github.com/MCCitiesNetwork/Exams.git")
                    url.set("https://github.com/MCCitiesNetwork/Exams")
                }
            }
        }
    }
}
