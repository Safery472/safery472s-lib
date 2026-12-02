plugins {
	id("net.fabricmc.fabric-loom-remap")
}

repositories {
	mavenCentral()
	maven {
		name = "Modrinth"
		url = uri("https://api.modrinth.com/maven")

		content {
			includeGroup("maven.modrinth")
		}
	}
}

dependencies {
	// Minecraft and Yarn's Mapping
	minecraft("com.mojang:minecraft:${providers.gradleProperty("minecraft_version").get()}")
    mappings("net.fabricmc:yarn:${providers.gradleProperty("yarn_mappings").get()}:v2")

	// Fabric Loader and Fabric API
	modImplementation("net.fabricmc:fabric-loader:${providers.gradleProperty("loader_version").get()}")
	modImplementation("net.fabricmc.fabric-api:fabric-api:${providers.gradleProperty("fabric_api_version").get()}")

	// Toml Parser
	implementation("org.tomlj:tomlj:2.2.0")
	include("org.tomlj:tomlj:2.2.0")
	implementation("org.antlr:antlr4-runtime:4.13.1")
	include("org.antlr:antlr4-runtime:4.13.1")
}

tasks.processResources {
	val version = version
	inputs.property("version", version)

	filesMatching("fabric.mod.json") {
		expand("version" to version)
	}
}

tasks.withType<JavaCompile>().configureEach {
	options.release = 21
}

java {
	withSourcesJar()

	sourceCompatibility = JavaVersion.VERSION_21
	targetCompatibility = JavaVersion.VERSION_21
}

tasks.jar {
	val projectName = project.name
	inputs.property("projectName", projectName)

	from("LICENSE", "NOTICE")
}