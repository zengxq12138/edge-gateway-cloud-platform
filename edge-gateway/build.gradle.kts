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
    implementation("io.vertx:vertx-lang-kotlin-coroutines")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.10.2")
    implementation("org.yaml:snakeyaml:2.4")
    implementation("org.slf4j:slf4j-api:2.0.17")
    runtimeOnly("ch.qos.logback:logback-classic:1.5.18")

    testImplementation(kotlin("test"))
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.10.2")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

application {
    mainClass = "com.example.iot.gateway.MainKt"
}

tasks.named<JavaExec>("run") {
    workingDir = rootProject.projectDir
}

tasks.register<JavaExec>("modbusSmoke") {
    group = "verification"
    description = "Reads the simulated relay and optionally writes a channel."
    classpath = sourceSets.main.get().runtimeClasspath
    mainClass = "com.example.iot.gateway.ModbusSmokeCheckKt"
    workingDir = rootProject.projectDir
}

tasks.test {
    useJUnitPlatform()
}

