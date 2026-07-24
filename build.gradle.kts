plugins {
    kotlin("jvm") version "2.4.10" apply false
    id("org.springframework.boot") version "4.1.0" apply false
}

allprojects {
    group = "com.example.iot"
    version = "0.1.0-SNAPSHOT"

    repositories {
        mavenCentral()
    }
}
