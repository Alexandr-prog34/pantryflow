plugins {
    `java-library`
    alias(libs.plugins.kotlin.jvm)
}

dependencies {
    api(project(":platform"))
    implementation("org.apache.kafka:kafka-clients:4.3.2")
}
