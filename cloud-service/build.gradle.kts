plugins {
    kotlin("jvm")
    application
}

val vertxVersion = "5.0.12"

kotlin {
    jvmToolchain(21)
}

dependencies {
    implementation(platform("io.vertx:vertx-stack-depchain:$vertxVersion"))
    implementation("io.vertx:vertx-core")
    implementation("org.slf4j:slf4j-api:2.0.17")
    runtimeOnly("ch.qos.logback:logback-classic:1.5.18")

    testImplementation(kotlin("test"))
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

application {
    mainClass = "com.example.iot.cloud.MainKt"
}

tasks.test {
    useJUnitPlatform()
}

