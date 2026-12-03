plugins {
    `java-library`
    alias(libs.plugins.kotlin.jvm)
    kotlin("plugin.serialization")
}

dependencies {
    api(project(":contracts"))
    api(ktorLibs.server.config.yaml)
    api(ktorLibs.server.core)
    api(ktorLibs.server.netty)
    implementation(ktorLibs.server.contentNegotiation)
    implementation(ktorLibs.serialization.kotlinx.json)
    implementation(ktorLibs.server.statusPages)
    implementation(ktorLibs.server.callLogging)
    api("io.grpc:grpc-netty-shaded:1.86.0")
    implementation("com.zaxxer:HikariCP:6.3.0")
    api("org.hibernate.orm:hibernate-core:6.6.42.Final")
    runtimeOnly("org.postgresql:postgresql:42.7.7")
    implementation("org.flywaydb:flyway-core:11.8.2")
    runtimeOnly("org.flywaydb:flyway-database-postgresql:11.8.2")
    runtimeOnly(libs.logback.classic)
}
