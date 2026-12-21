plugins {
    `java-library`
    id("exams-conventions")
}

// core holds the exam rules, file parsing and persistence. It has no Paper dependency, so a
// Bukkit import here fails to compile and its rules test without a server.
dependencies {
    api(projects.api)
    api(libs.configurate.yaml)
    implementation(libs.plugin.infrastructure)
    implementation(libs.mybatis)
    implementation(libs.sqlite.jdbc)
}
