plugins {
  alias(tools.plugins.projects.kotlin.jvm)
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
        artifact = libs.protobuf.protoc.get().toString()
    }
    generateProtoTasks {
        all().forEach {
            it.builtins {
                create("kotlin")
            }
        }
    }
}

