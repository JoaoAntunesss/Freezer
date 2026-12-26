import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    id("com.google.gms.google-services")
}

// A chave da IA (Groq) fica em local.properties (GROQ_API_KEY=...), que não vai para o Git.
val chavesLocais = Properties().apply {
    val f = rootProject.file("local.properties")
    if (f.exists()) f.inputStream().use { load(it) }
}

android {
    namespace = "com.example.congelador"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.example.congelador"
        minSdk = 24
        targetSdk = 35
        versionCode = 15
        versionName = "1.11"
        buildConfigField("String", "GROQ_API_KEY", "\"${chavesLocais.getProperty("GROQ_API_KEY", System.getenv("GROQ_API_KEY") ?: "")}\"")

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    // Chave de assinatura fixa: no GitHub Actions vem dos segredos; neste PC, de local.properties (KEYSTORE=..., KEYSTORE_PASS=..., KEY_ALIAS=...).
    // Assim todos os APKs têm a mesma assinatura e cada versão nova instala por cima da anterior.
    val ficheiroChave = System.getenv("CI_KEYSTORE") ?: chavesLocais.getProperty("KEYSTORE")
    val senhaChave = System.getenv("CI_KS_PASS") ?: chavesLocais.getProperty("KEYSTORE_PASS")
    val aliasChave = System.getenv("CI_KEY_ALIAS") ?: chavesLocais.getProperty("KEY_ALIAS")
    if (ficheiroChave != null && senhaChave != null && aliasChave != null) {
        signingConfigs {
            create("fixa") {
                storeFile = file(ficheiroChave)
                storePassword = senhaChave
                keyAlias = aliasChave
                keyPassword = senhaChave
            }
        }
    }

    buildTypes {
        debug {
            signingConfigs.findByName("fixa")?.let { signingConfig = it }
        }
        release {
            signingConfigs.findByName("fixa")?.let { signingConfig = it }
            optimization {
                enable = true
                packageScope = setOf("androidx.**", "kotlin.**", "kotlinx.**")
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    testOptions { unitTests { isIncludeAndroidResources = true; all { it.systemProperty("roborazzi.test.record", "true"); it.systemProperty("robolectric.pixelCopyRenderMode", "hardware"); it.maxHeapSize = "4g"; it.testLogging { showStandardStreams = true; exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL } } } }
    buildFeatures {
        compose = true
        buildConfig = true
    }
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)

    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.6.2")
    implementation("androidx.compose.material:material-icons-extended")
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    testImplementation(libs.junit)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)
    implementation("androidx.navigation:navigation-compose:2.7.7")
    implementation("androidx.work:work-runtime-ktx:2.9.1")
    implementation("androidx.exifinterface:exifinterface:1.3.7")
    implementation(platform("com.google.firebase:firebase-bom:33.0.0"))

    // Os serviços que vamos usar na Arca:
    // Google ML Kit Barcode Scanning
    implementation("com.google.mlkit:barcode-scanning:17.3.0")

    // AndroidX CameraX (para gerir a câmara e pré-visualização)
    val cameraxVersion = "1.4.1"
    implementation("androidx.camera:camera-core:$cameraxVersion")
    implementation("androidx.camera:camera-camera2:$cameraxVersion")
    implementation("androidx.camera:camera-lifecycle:$cameraxVersion")
    implementation("androidx.camera:camera-view:$cameraxVersion")

    // Autenticação e Firebase
    implementation("androidx.credentials:credentials:1.3.0")
    implementation("androidx.credentials:credentials-play-services-auth:1.3.0")
    implementation("com.google.android.libraries.identity.googleid:googleid:1.1.1")
    implementation("com.google.firebase:firebase-database-ktx")
    implementation("com.google.firebase:firebase-auth")
    implementation("com.google.firebase:firebase-firestore")
    implementation("com.google.android.gms:play-services-auth:21.0.0")
    testImplementation("org.robolectric:robolectric:4.16")
    testImplementation(platform(libs.androidx.compose.bom))
    testImplementation("androidx.compose.ui:ui-test-junit4")
    testImplementation("androidx.test:core-ktx:1.6.1")
    testImplementation("androidx.test.ext:junit:1.2.1")
    testImplementation("io.github.takahirom.roborazzi:roborazzi:1.46.1")
    testImplementation("io.github.takahirom.roborazzi:roborazzi-compose:1.46.1")
}
