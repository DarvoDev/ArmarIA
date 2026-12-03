import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
}

android {
    namespace = "com.example.armariointeligente"
    compileSdk {
        version = release(36) {
            minorApiLevel = 1
        }
    }

    defaultConfig {
        applicationId = "com.example.armariointeligente"
        minSdk = 24
        targetSdk = 36
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        // Llaves de las APIs: se ponen en local.properties (no se sube a git)
        //   OWM_API_KEY=llave de OpenWeatherMap (clima)
        //   MOCKAPI_KEY=llave de MockAPI (calendario)
        //   X-API-Key=llave del servicio que quita el fondo de las fotos
        val props = Properties()
        val archivo = rootProject.file("local.properties")
        if (archivo.exists()) archivo.inputStream().use { props.load(it) }
        buildConfigField("String", "OWM_API_KEY", "\"${props.getProperty("OWM_API_KEY", "")}\"")
        buildConfigField("String", "MOCKAPI_KEY", "\"${props.getProperty("MOCKAPI_KEY", "")}\"")
        buildConfigField("String", "FONDO_API_KEY", "\"${props.getProperty("X-API-Key", "")}\"")
    }

    buildFeatures {
        buildConfig = true
    }

    buildTypes {
        release {
            optimization {
                enable = false
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
}

dependencies {
    implementation(libs.activity.ktx)
    implementation(libs.appcompat)
    implementation(libs.constraintlayout)
    implementation(libs.material)
    implementation(libs.volley)
    testImplementation(libs.junit)
    androidTestImplementation(libs.espresso.core)
    androidTestImplementation(libs.ext.junit)
}