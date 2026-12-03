plugins {
    application
    alias(libs.plugins.kotlin.jvm)
}

application {
    mainClass = "io.ktor.server.netty.EngineMain"
}

dependencies {
    implementation(project(":messaging"))
}
