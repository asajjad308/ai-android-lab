plugins {
    kotlin("jvm") version "2.3.20"
    id("com.gradleup.shadow") version "8.3.9"   // builds one runnable jar with all dependencies
    application
}

repositories { mavenCentral() }

dependencies {
    // Official MCP Kotlin SDK (client + server). Check the latest version:
    // https://central.sonatype.com/artifact/io.modelcontextprotocol/kotlin-sdk
    implementation("io.modelcontextprotocol:kotlin-sdk:0.16.0")
    // Logs go to stderr, so they never corrupt the MCP stdio channel
    implementation("org.slf4j:slf4j-simple:2.0.17")
}

kotlin { jvmToolchain(17) }

application {
    // Pick which program to run:  ./gradlew run -Pmain=GroqChatbotKt
    mainClass.set(providers.gradleProperty("main").getOrElse("HelloServerKt"))
}

tasks.named<JavaExec>("run") {
    standardInput = System.`in`   // lets the chatbots read what you type
}
