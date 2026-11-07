plugins {
    java
    id("com.gradleup.shadow") version "9.0.2"
}

group = "dev.payday"
version = "0.1.0-SNAPSHOT"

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
    maven("https://repo.extendedclip.com/content/repositories/placeholderapi/")
    maven("https://repo.essentialsx.net/releases/")
    maven("https://jitpack.io")
}

dependencies {
    compileOnly("io.papermc.paper:paper-api:26.2.build.121-stable")

    compileOnly("me.clip:placeholderapi:2.11.6")
    compileOnly("com.github.MilkBowl:VaultAPI:1.7.1") {
        exclude(group = "org.bukkit", module = "bukkit")
    }
    compileOnly("net.essentialsx:EssentialsX:2.20.1") {
        exclude(group = "org.bukkit", module = "bukkit")
        exclude(group = "org.spigotmc", module = "spigot-api")
        exclude(group = "io.papermc.paper", module = "paper-api")
    }

    implementation("org.bstats:bstats-bukkit:3.1.0")
    implementation("org.xerial:sqlite-jdbc:3.49.1.0")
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
    archiveBaseName.set("payday")
    archiveClassifier.set("")
    relocate("org.bstats", "dev.payday.lib.bstats")
    // sqlite-jdbc keeps its package; relocating breaks Class.forName("org.sqlite.JDBC")
    minimize {
        exclude(dependency("org.bstats:bstats-bukkit:.*"))
        exclude(dependency("org.xerial:sqlite-jdbc:.*"))
    }
}

tasks.build {
    dependsOn(tasks.shadowJar)
}

tasks.jar {
    enabled = false
}
