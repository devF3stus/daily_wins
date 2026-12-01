plugins {
    kotlin("jvm") version "2.4.0"
    kotlin("plugin.serialization") version "2.4.0"
    application
}

group = "dev.example"
version = "0.1.0"

repositories {
    mavenCentral()
}

dependencies {
    val ktorVersion = "3.6.2"

    implementation("io.ktor:ktor-server-core:$ktorVersion")
    implementation("io.ktor:ktor-server-netty:$ktorVersion")
    implementation("io.ktor:ktor-server-content-negotiation:$ktorVersion")
    implementation("io.ktor:ktor-serialization-kotlinx-json:$ktorVersion")
    implementation("io.ktor:ktor-server-auth:$ktorVersion")
    implementation("io.ktor:ktor-server-auth-jwt:$ktorVersion")
    implementation("io.ktor:ktor-server-status-pages:$ktorVersion")
    implementation("ch.qos.logback:logback-classic:1.5.25")

    implementation(platform("org.mongodb:mongodb-driver-bom:5.14.0"))
    implementation("org.mongodb:mongodb-driver-kotlin-coroutine")

    implementation("io.github.cdimascio:dotenv-kotlin:6.5.1")
    implementation("com.auth0:java-jwt:4.6.2")
}

kotlin {
    jvmToolchain(17)
}

application {
    mainClass.set("dev.example.ApplicationKt")
}
