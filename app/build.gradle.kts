plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("com.google.devtools.ksp")
}

val numero = System.getenv("NUMERO_VERSION")?.toInt() ?: 1
val llave: String? = System.getenv("LLAVE_ARCHIVO")
// Las pruebas ponen aquí un Gemini de mentira.
val gemini = findProperty("gemini") ?: "https://generativelanguage.googleapis.com"

android {
    namespace = "com.autoiajm.app"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.autoiajm.app"
        minSdk = 29
        targetSdk = 35
        versionCode = numero
        versionName = "1.$numero"
        buildConfigField("String", "GEMINI_URL", "\"$gemini\"")
    }

    signingConfigs {
        if (llave != null) create("publicar") {
            storeFile = file(llave)
            storePassword = System.getenv("LLAVE_CLAVE")
            keyAlias = "autoiajm"
            keyPassword = System.getenv("LLAVE_CLAVE")
        }
    }

    buildTypes {
        release {
            signingConfig = signingConfigs.findByName("publicar")
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.09.00")
    implementation(composeBom)
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.activity:activity-compose:1.9.2")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.navigation:navigation-compose:2.8.0")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.5")

    // Room
    val roomVersion = "2.6.1"
    implementation("androidx.room:room-runtime:$roomVersion")
    implementation("androidx.room:room-ktx:$roomVersion")
    ksp("androidx.room:room-compiler:$roomVersion")

    // WorkManager & DataStore
    implementation("androidx.work:work-runtime-ktx:2.9.1")
    implementation("androidx.datastore:datastore-preferences:1.1.1")
}
