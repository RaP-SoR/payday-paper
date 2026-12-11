plugins {
    java
    id("com.gradleup.shadow") version "9.6.1"
}

group = "dev.payday"
version = "0.1.0-SNAPSHOT"

/** Matches {@code api-version} in plugin.yml; use this in the release JAR name (26.2, 26.3, …). */
val paperApiLine = "26.2"
val paperApiArtifact = "26.2.build.135-stable"

java {
    toolchain {
        languageVersion.set(JavaLanguageVersion.of(25))
    }
}

repositories {
    mavenCentral()
    maven("https://repo.papermc.io/repository/maven-public/") {
        name = "papermc"
    }
    maven("https://repo.helpch.at/releases/")
    maven("https://jitpack.io")
}

dependencies {
    compileOnly("io.papermc.paper:paper-api:$paperApiArtifact")

    compileOnly("me.clip:placeholderapi:2.12.3")
    compileOnly("com.github.MilkBowl:VaultAPI:1.7.1") {
        exclude(group = "org.bukkit", module = "bukkit")
    }

    implementation("org.bstats:bstats-bukkit:3.2.1")
}

tasks.processResources {
    val props = mapOf("version" to version)
    inputs.properties(props)
    filesMatching("plugin.yml") {
        expand(props)
    }
}

tasks.withType<JavaCompile> {
    options.encoding = "UTF-8"
    options.release.set(25)
}

tasks.shadowJar {
    archiveFileName.set("payday-${project.version}-paper-${paperApiLine}.jar")
    relocate("org.bstats", "dev.payday.lib.bstats")
    minimize {
        exclude(dependency("org.bstats:bstats-bukkit:.*"))
    }
}

tasks.build {
    dependsOn(tasks.shadowJar)
}

tasks.jar {
    enabled = false
}
