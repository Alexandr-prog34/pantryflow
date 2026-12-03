import org.jetbrains.kotlin.gradle.dsl.KotlinJvmProjectExtension

plugins {
    alias(libs.plugins.kotlin.jvm) apply false
    kotlin("plugin.serialization") version "2.4.0" apply false
    id("com.google.protobuf") version "0.10.1" apply false
    id("org.jlleitschuh.gradle.ktlint") version "14.1.0"
}

subprojects {
    group = "com.pantryflow"
    version = "1.0.0-SNAPSHOT"

    pluginManager.withPlugin("org.jetbrains.kotlin.jvm") {
        extensions.configure<KotlinJvmProjectExtension> { jvmToolchain(17) }
        apply(plugin = "org.jlleitschuh.gradle.ktlint")
    }
    tasks.withType<Test>().configureEach { useJUnitPlatform() }
}
