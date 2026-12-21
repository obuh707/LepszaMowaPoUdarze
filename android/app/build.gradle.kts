plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

/**
 * Naturalne głosy lektora (Piper) przez sherpa-onnx – biblioteki nie ma w Maven Central, więc pobieramy
 * ją raz z wydań na GitHubie do folderu libs/ (pomijany w gicie). Wersja 1.x: 2.x nie ma już wbudowanej
 * wymowy (espeak-ng) potrzebnej głosom Piper.
 */
val sherpaVersion = "1.13.6"
fun sherpaAar(): File {
    val f = file("libs/sherpa-onnx-$sherpaVersion.aar")
    if (!f.exists()) {
        f.parentFile.mkdirs()
        val tmp = File(f.path + ".part")
        // GitHub czasem odpowiada chwilowym błędem (502) – kilka prób z przerwą
        var attempt = 0
        while (true) {
            try {
                uri("https://github.com/k2-fsa/sherpa-onnx/releases/download/v$sherpaVersion/${f.name}").toURL().openStream()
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

android {
    // przykładowy pakiet materiałów dla testu zrzutów ekranu
    sourceSets["androidTest"].assets.srcDir("../../docs")
    namespace = "pl.treningwymowy.app"
    compileSdk = 35

    defaultConfig {
        applicationId = "pl.mowapoudarze.app"   // inny niż Lepsza Mowa – obie aplikacje mogą być zainstalowane jednocześnie
        minSdk = 29
        targetSdk = 35
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        versionCode = 30
        versionName = "2.3.5"
        // tylko telefony (ARM) – biblioteki dla emulatorów x86 tylko powiększałyby aplikację
        ndk { abiFilters += listOf("arm64-v8a", "armeabi-v7a") }
    }

    // stały klucz – wersje z GitHuba i zbudowane u siebie można instalować jedna na drugiej (bez utraty historii)
    signingConfigs {
        getByName("debug") {
            storeFile = rootProject.file("keystore/debug.jks")
            storePassword = "android"
            keyAlias = "androiddebugkey"
            keyPassword = "android"
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
        }
    }
    packaging {
        jniLibs { useLegacyPackaging = true }
        resources { excludes += listOf("META-INF/LICENSE*", "META-INF/NOTICE*", "META-INF/DEPENDENCIES") }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.appcompat:appcompat:1.7.0")
    implementation("androidx.activity:activity-ktx:1.9.3")
    implementation("androidx.exifinterface:exifinterface:1.3.7")
    // podgląd z przedniej kamery („lusterko”) przy ćwiczeniach artykulacji
    implementation("androidx.camera:camera-camera2:1.3.4")
    implementation("androidx.camera:camera-lifecycle:1.3.4")
    implementation("androidx.camera:camera-view:1.3.4")
    // rozpoznawanie mowy offline
    implementation("com.alphacephei:vosk-android:0.3.47@aar")
    implementation("net.java.dev.jna:jna:5.13.0@aar")
    // lektor: głosy Piper (sherpa-onnx) i rozpakowanie pobranych głosów (.tar.bz2)
    implementation(files(sherpaAar()))
    implementation("org.apache.commons:commons-compress:1.27.1")
    testImplementation("junit:junit:4.13.2")
    androidTestImplementation("androidx.test:runner:1.6.2")
    androidTestImplementation("androidx.test:rules:1.6.1")
    androidTestImplementation("androidx.test:core-ktx:1.6.1")
    androidTestImplementation("androidx.test.ext:junit:1.2.1")
}
