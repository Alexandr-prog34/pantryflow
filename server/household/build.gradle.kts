plugins {
    application
    alias(libs.plugins.kotlin.jvm)
}

application {
    mainClass = "io.ktor.server.netty.EngineMain"
}

dependencies {
    implementation(project(":platform"))
    implementation("io.ktor:ktor-server-swagger:3.6.0")
    runtimeOnly("org.webjars:swagger-ui:5.20.1")
}
