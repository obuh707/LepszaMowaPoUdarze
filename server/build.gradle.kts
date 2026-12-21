plugins {
    kotlin("jvm") version "2.0.21"
    application
}

version = "1.0.0"

dependencies {
    implementation("org.json:json:20240303")
    testImplementation(kotlin("test"))
}

kotlin {
    compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) }
}
java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

application {
    mainClass.set("pl.lepszamowa.serwer.MainKt")
    applicationName = "LepszaMowaSerwer"
    applicationDefaultJvmArgs = listOf("-Dfile.encoding=UTF-8")
}

tasks.test { useJUnitPlatform() }

/** Moduły Javy: serwer HTTP (jdk.httpserver), małe okno (java.desktop), polskie daty. */
val runtimeModules = "java.base,java.desktop,java.logging,jdk.httpserver,jdk.localedata,jdk.charsets"

/** Gotowy program dla Windows (folder z LepszaMowaSerwer.exe, z Javą w środku) – bez instalowania. */
tasks.register<Exec>("windowsApp") {
    group = "distribution"
    dependsOn("installDist")
    val lib = layout.buildDirectory.dir("install/LepszaMowaSerwer/lib").get().asFile
    val out = layout.buildDirectory.dir("windows").get().asFile
    doFirst { out.deleteRecursively(); out.mkdirs() }
    commandLine("jpackage", "--type", "app-image", "--name", "LepszaMowaSerwer",
        "--app-version", project.version.toString(), "--vendor", "LepszaMowa",
        "--input", lib.absolutePath, "--main-jar", "LepszaMowaSerwer-${project.version}.jar",
        "--main-class", "pl.lepszamowa.serwer.MainKt",
        "--icon", file("packaging/LepszaMowa.ico").absolutePath,
        "--java-options", "-Dfile.encoding=UTF-8",
        "--add-modules", runtimeModules,
        "--dest", out.absolutePath)
}
