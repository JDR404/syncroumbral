import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "app.syncroapp.umbral"
    compileSdk = 36

    defaultConfig {
        // Identificador en Android y en Google Play (permanente una vez publicada). El `namespace` del código no cambia.
        applicationId = "dev.syncroapp.syncroumbral"
        minSdk = 26
        targetSdk = 36
        versionCode = 26
        versionName = "0.9.3"
    }

    // La clave de firma NO está en el repositorio: cada quien genera la suya (ver docs/INSTALACION.md) y la describe en
    // android/keystore.properties (storeFile, storePassword, keyAlias, keyPassword). Sin ese archivo el release sale sin firmar.
    val ksFile = rootProject.file("keystore.properties")
    val ks = Properties().apply { if (ksFile.exists()) ksFile.inputStream().use { load(it) } }
    signingConfigs {
        if (ks.isNotEmpty()) {
            create("release") {
                storeFile = file(ks.getProperty("storeFile"))
                storePassword = ks.getProperty("storePassword")
                keyAlias = ks.getProperty("keyAlias")
                keyPassword = ks.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        debug {
            // Se instala junto a la versión de producción (otra app, otra vinculación): probar no rompe la que usas a diario.
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
        }
        release {
            // Versión de producción: no depurable (nadie puede leer sus datos con adb run-as), código reducido y ofuscado.
            isDebuggable = false
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = signingConfigs.findByName("release")
        }
    }
    testOptions {
        unitTests.isIncludeAndroidResources = true
        // Las capturas (ShotsTest) dibujan muchas pantallas: con la memoria por defecto el proceso de pruebas se queda sin ella.
        unitTests.all { it.maxHeapSize = "2g" }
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
    testImplementation("junit:junit:4.13.2")
    // Solo pruebas: clases de Android reales en la JVM (archivos, preferencias, permisos, notificaciones). No va en la app.
    testImplementation("org.robolectric:robolectric:4.14.1")
    testImplementation("androidx.test:core:1.6.1")
    implementation("androidx.core:core-ktx:1.15.0")
    // Componentes Material 3 oficiales (Apache-2.0): botones, navegación, diálogos, temas claro/oscuro y colores del fondo.
    implementation("com.google.android.material:material:1.13.0")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    // Lector de QR dentro de la propia app (Apache-2.0): sin servicios de Google ni telemetría.
    implementation("com.journeyapps:zxing-android-embedded:4.3.0")
}
