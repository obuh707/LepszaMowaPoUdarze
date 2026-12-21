plugins {
    kotlin("jvm") version "2.0.21"
    application
}

version = "2.3.6"

/**
 * Naturalne głosy lektora (Piper) przez sherpa-onnx – tej biblioteki nie ma w Maven Central,
 * więc pobieramy ją raz z wydań na GitHubie do folderu libs/ (pomijany w gicie).
 */
val sherpaVersion = "1.13.6"   // 2.x nie ma już wbudowanej wymowy (espeak-ng) potrzebnej głosom Piper
fun sherpaJar(name: String): File {
    val f = file("libs/$name")
    if (!f.exists()) {
        f.parentFile.mkdirs()
        val tmp = File(f.path + ".part")
        // GitHub czasem odpowiada chwilowym błędem (502) – kilka prób z przerwą
        var attempt = 0
        while (true) {
            try {
                uri("https://github.com/k2-fsa/sherpa-onnx/releases/download/v$sherpaVersion/$name").toURL().openStream()
                    .use { i -> tmp.outputStream().use { i.copyTo(it) } }
                break
            } catch (e: java.io.IOException) {
                if (++attempt >= 5) throw e
                Thread.sleep(5000L * attempt)
            }
        }
        tmp.renameTo(f)
    }
    return f
}

dependencies {
    implementation(files(sherpaJar("sherpa-onnx-jvm-$sherpaVersion.jar"), sherpaJar("sherpa-onnx-native-lib-win-x64-$sherpaVersion.jar")))
    implementation("org.apache.commons:commons-compress:1.27.1")   // rozpakowanie głosów (.tar.bz2)
    implementation("com.alphacephei:vosk:0.3.45")       // rozpoznawanie mowy offline (biblioteki dla Windows w środku)
    implementation("net.java.dev.jna:jna:5.13.0")
    implementation("org.json:json:20240303")
    implementation("com.formdev:flatlaf:3.5.1")          // nowoczesny wygląd okien
}

/**
 * Wspólny kod z aplikacją na Androida: analiza głosu, ocena wymowy, treści ćwiczeń, historia.
 * Te pliki nie zależą od Androida, więc kompilują się także na komputerze.
 */
val shared = listOf(
    "ProsodyAnalyzer", "VoiceAnalysis", "SpeechMetrics", "SentenceMatcher", "WordMatcher",
    "SpontaneousContent", "VoiceContent", "RelaxContent", "WordSets", "ExerciseLists",
    "SpontaneousHistory", "DemoData", "RateDefinition", "VoskEngine", "VoiceExerciseAnalyzer", "SpontaneousAnalyzer", "Unsplash", "SpeechLlm", "PiperVoices",
    "LadderContent", "CommunicationContent", "Materials", "ServerSync", "StrokeContent"
)

sourceSets {
    main {
        kotlin {
            srcDir("../android/app/src/main/java")
            include("pl/lepszamowa/**", "android/**")
            shared.forEach { include("pl/treningwymowy/app/$it.kt") }
        }
    }
}

kotlin {
    compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) }
}
java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

application {
    mainClass.set("pl.lepszamowa.desktop.MainKt")
    applicationName = "MowaPoUdarze"
    applicationDefaultJvmArgs = listOf("-Dfile.encoding=UTF-8", "-Djna.encoding=UTF-8", "-Dsun.java2d.uiScale.enabled=true")
}

/** Moduły Javy dołączane do programu (okna, dźwięk, HTTPS do pobrania modelu, polskie daty, JNA). */
val runtimeModules = "java.se,jdk.crypto.ec,jdk.crypto.cryptoki,jdk.localedata,jdk.charsets,jdk.unsupported,jdk.zipfs,jdk.accessibility"

/** Gotowy program dla Windows (folder z MowaPoUdarze.exe, z Javą w środku) – bez instalowania. */
tasks.register<Exec>("windowsApp") {
    group = "distribution"
    dependsOn("installDist")
    val lib = layout.buildDirectory.dir("install/MowaPoUdarze/lib").get().asFile
    val out = layout.buildDirectory.dir("windows").get().asFile
    doFirst { out.deleteRecursively(); out.mkdirs() }
    commandLine("jpackage", "--type", "app-image", "--name", "MowaPoUdarze",
        "--app-version", project.version.toString(), "--vendor", "MowaPoUdarze",
        "--input", lib.absolutePath, "--main-jar", "MowaPoUdarze-${project.version}.jar",
        "--main-class", "pl.lepszamowa.desktop.MainKt",
        "--icon", file("packaging/MowaPoUdarze.ico").absolutePath,
        "--java-options", "-Dfile.encoding=UTF-8", "--java-options", "-Djna.encoding=UTF-8",
        "--add-modules", runtimeModules,
        "--dest", out.absolutePath)
}

/** Instalator .msi (wymaga WiX Toolset 3 – na serwerach GitHuba jest zainstalowany). */
tasks.register<Exec>("windowsMsi") {
    group = "distribution"
    dependsOn("installDist")
    val lib = layout.buildDirectory.dir("install/MowaPoUdarze/lib").get().asFile
    val out = layout.buildDirectory.dir("msi").get().asFile
    doFirst { out.deleteRecursively(); out.mkdirs() }
    commandLine("jpackage", "--type", "msi", "--name", "MowaPoUdarze",
        "--app-version", project.version.toString(), "--vendor", "MowaPoUdarze",
        "--input", lib.absolutePath, "--main-jar", "MowaPoUdarze-${project.version}.jar",
        "--main-class", "pl.lepszamowa.desktop.MainKt",
        "--icon", file("packaging/MowaPoUdarze.ico").absolutePath,
        "--java-options", "-Dfile.encoding=UTF-8", "--java-options", "-Djna.encoding=UTF-8",
        "--add-modules", runtimeModules,
        "--win-menu", "--win-shortcut", "--win-dir-chooser", "--win-per-user-install",
        "--win-menu-group", "MowaPoUdarze",
        "--win-upgrade-uuid", "8343aeed-8f33-4d77-92f7-43be278d2931",   // inny niż Lepsza Mowa – instalują się obok siebie
        "--dest", out.absolutePath)
}
