plugins {
  alias(libs.plugins.local.kotlin.jvm)
  alias(libs.plugins.protobuf)
  `maven-publish`
}

dependencies {
    implementation(libs.protobuf.kotlin)
}

publishing {
  publications {
    create<MavenPublication>("maven") {
      from(components["java"])
    }
  }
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

