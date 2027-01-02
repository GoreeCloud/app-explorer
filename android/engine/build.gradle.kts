plugins {
    id("org.jetbrains.kotlin.jvm")
}
// Plain Kotlin without Android, so every rule can be tested on any computer.
java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}
kotlin { compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) } }
dependencies {
    api("com.google.code.gson:gson:2.13.2")
    testImplementation("junit:junit:4.13.2")
}
