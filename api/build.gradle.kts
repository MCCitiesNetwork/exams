plugins {
    `java-library`
    id("exams-conventions")
    id("exams-publish")
}

dependencies {
    // compileOnly, not compileOnlyApi: core uses ExamAttempt and AttemptOutcome and must not see
    // Paper. Plugins compiling against the events have Paper on their own classpath already.
    compileOnly(libs.paper.api)
    testImplementation(libs.paper.api)
}

publishing {
    publications {
        create<MavenPublication>("maven") {
            // Prefixed: a bare "api" would claim a generic coordinate in a shared repository.
            artifactId = "exams-api"
            from(components["java"])
            pom {
                name.set("Exams API")
                description.set("Events and attempt views for the Exams plugin")
            }
        }
    }
}
