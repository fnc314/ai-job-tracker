plugins {
  alias(libs.plugins.local.kotlin.jvm)
  alias(libs.plugins.protobuf)
}

dependencies {
    implementation(libs.protobuf.kotlin)
}

protobuf {
    protoc {
        artifact = "com.google.protobuf:protoc:4.28.2"
    }
    generateProtoTasks {
        all().forEach {
            it.builtins {
                create("kotlin")
            }
        }
    }
}

