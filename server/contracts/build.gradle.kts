plugins {
    `java-library`
    id("com.google.protobuf")
}

java { toolchain.languageVersion.set(JavaLanguageVersion.of(17)) }

val grpcVersion = "1.86.0"
val protobufVersion = "3.25.9"

dependencies {
    api("io.grpc:grpc-protobuf:$grpcVersion")
    api("io.grpc:grpc-stub:$grpcVersion")
    api("com.google.protobuf:protobuf-java:$protobufVersion")
    compileOnly("javax.annotation:javax.annotation-api:1.3.2")
}

protobuf {
    protoc { artifact = "com.google.protobuf:protoc:$protobufVersion" }
    plugins {
        create("grpc") { artifact = "io.grpc:protoc-gen-grpc-java:$grpcVersion" }
    }
    generateProtoTasks {
        all().configureEach { plugins { create("grpc") } }
    }
}
