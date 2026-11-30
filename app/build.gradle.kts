plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

// Servidor Supabase del proyecto «gastos-ansiedad-unsch». La clave anon es pública por diseño:
// las políticas RLS solo permiten INSERTAR (ver supabase/esquema.sql).
val supabaseUrl: String = System.getenv("SUPABASE_URL")?.takeIf { it.isNotBlank() } ?: "https://jzeoaxbnespuowvynjlv.supabase.co"
val supabaseKey: String = System.getenv("SUPABASE_ANON_KEY")?.takeIf { it.isNotBlank() }
    ?: "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.eyJpc3MiOiJzdXBhYmFzZSIsInJlZiI6Imp6ZW9heGJuZXNwdW93dnluamx2Iiwicm9sZSI6ImFub24iLCJpYXQiOjE3OTYwNDA1MTUsImV4cCI6MjExMTYxNjUxNX0.vuZHq0V4vgLY-IW-P0i8yGvvnyzLNqt20BH5mXbcyCw"

android {
    namespace = "pe.edu.unsch.gastos"
    compileSdk = 34

    defaultConfig {
        applicationId = "pe.edu.unsch.gastos"
        minSdk = 26
        targetSdk = 34
        versionCode = 2
        versionName = "0.2-piloto"
        buildConfigField("String", "SUPABASE_URL", "\"$supabaseUrl\"")
        buildConfigField("String", "SUPABASE_KEY", "\"$supabaseKey\"")
    }

    buildTypes {
        release {
            isMinifyEnabled = false
        }
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    composeOptions {
        kotlinCompilerExtensionVersion = "1.5.14"
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.activity:activity-compose:1.9.0")
    implementation(platform("androidx.compose:compose-bom:2024.06.00"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.1")
    implementation("com.google.mlkit:text-recognition:16.0.0")
    implementation("androidx.work:work-runtime-ktx:2.9.0")
}
