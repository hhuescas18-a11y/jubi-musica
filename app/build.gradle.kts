plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

// La llave de firma llega por variables de entorno (secretos de GitHub), nunca dentro del código.
val llavePath: String? = System.getenv("JUBI_KEYSTORE_PATH")

android {
    namespace = "com.vidayretiroconh.jubimusica"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.vidayretiroconh.jubimusica"
        minSdk = 29          // Android 10 en adelante
        targetSdk = 35
        versionCode = (System.getenv("JUBI_VERSION_CODE") ?: "1").toInt()
        versionName = "13.1"
        // Solo celulares reales (todos usan procesador ARM): el instalable pesa mucho menos
        if (System.getenv("JUBI_TODAS_ABI") != "1") ndk { abiFilters += listOf("arm64-v8a", "armeabi-v7a") }
        // la autoprueba solo existe en el armado del celular virtual de GitHub
        buildConfigField("Boolean", "AUTOPRUEBA", if (System.getenv("JUBI_AUTOPRUEBA") == "1") "true" else "false")
    }

    signingConfigs {
        if (llavePath != null) {
            create("jubi") {
                storeFile = file(llavePath)
                storePassword = System.getenv("JUBI_KEYSTORE_PASSWORD")
                keyAlias = System.getenv("JUBI_KEY_ALIAS")
                keyPassword = System.getenv("JUBI_KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            // Seguridad: el código se encoge y se revuelve (R8). Quien abra el instalable ve nombres sin sentido.
            isMinifyEnabled = true
            isShrinkResources = true
            isDebuggable = false
            if (llavePath != null) signingConfig = signingConfigs.getByName("jubi")
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            // Huella de la llave oficial: la app revisa al abrir que nadie la haya vuelto a firmar
            buildConfigField("String", "FIRMA_OFICIAL", "\"${System.getenv("JUBI_FIRMA_SHA256") ?: ""}\"")
        }
        debug {
            buildConfigField("String", "FIRMA_OFICIAL", "\"\"")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    buildFeatures { compose = true; buildConfig = true }
    // los modelos de IA del karaoke se guardan sin comprimir (se leen más rápido)
    androidResources { noCompress += "onnx" }
    testOptions {
        unitTests {
            isIncludeAndroidResources = true
            all { it.maxHeapSize = "3g" }
        }
    }
    lint {
        // La revisión de estilo no debe detener la construcción del instalable
        abortOnError = false
        checkReleaseBuilds = false
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.12.01")
    implementation(composeBom)
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("androidx.documentfile:documentfile:1.0.1")
    implementation("androidx.media3:media3-exoplayer:1.5.1")
    implementation("androidx.media3:media3-session:1.5.1")
    implementation("androidx.media3:media3-ui:1.5.1")
    implementation("androidx.media3:media3-transformer:1.5.1")
    implementation("androidx.media3:media3-effect:1.5.1")
    // «Mandar a…»: Nest Hub, bocinas Nest, Chromecast y Google TV (reproductor estándar de Google, sin costo)
    implementation("com.google.android.gms:play-services-cast-framework:22.0.0")
    implementation("androidx.mediarouter:mediarouter:1.7.0")
    // Traductor sin internet (los modelos de idioma se bajan una sola vez, gratis y sin anuncios)
    implementation("com.google.mlkit:translate:17.0.3")
    implementation("com.google.mlkit:language-id:17.0.6")
    // Karaoke con IA: separa la voz de la música dentro del celular
    implementation("com.microsoft.onnxruntime:onnxruntime-android:1.20.0")
    implementation("io.coil-kt:coil-compose:2.7.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")
    implementation("androidx.work:work-runtime-ktx:2.10.0")
    // QR de la Fiesta Cocoteando
    implementation("com.google.zxing:core:3.5.3")
    implementation("androidx.exifinterface:exifinterface:1.3.7")

    // Fotos automáticas de las pantallas (solo para revisión; no van dentro de la app)
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.robolectric:robolectric:4.14.1")
    testImplementation("androidx.test:core:1.6.1")
    testImplementation(composeBom)
    testImplementation("androidx.compose.ui:ui-test-junit4")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
}
