// Lab 0 · Chatbot, agent and agentic AI in Kotlin (JDK 17+)
// Run one program:   ./gradlew run -q --console=plain -Pmain=ChatbotKt
//                    ./gradlew run -q --console=plain -Pmain=AgentKt
//                    ./gradlew run -q --console=plain -Pmain=AgenticAiKt
plugins {
    kotlin("jvm") version "2.3.20"
    application
}

repositories { mavenCentral() }

dependencies {
    // JSON only. HTTP uses the JDK's built-in HttpClient.
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.9.0")
}

kotlin { jvmToolchain(17) }

application {
    mainClass.set(providers.gradleProperty("main").getOrElse("ChatbotKt"))
}

tasks.named<JavaExec>("run") {
    standardInput = System.`in`              // lets the programs read what you type
    workingDir = project.projectDir           // ./workspace is created next to this file
}
