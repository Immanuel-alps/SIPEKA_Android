import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
}

// Pertemuan 13: URL & publishable key Supabase dibaca dari local.properties (tidak ikut ke Git)
val localProps = Properties().apply {
    val file = rootProject.file("local.properties")
    if (file.exists()) file.inputStream().use { load(it) }
}

android {
    namespace = "com.example.sipeka"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.example.sipeka"
        minSdk = 29
        targetSdk = 37
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        buildConfigField("String", "SUPABASE_URL", "\"${localProps.getProperty("SUPABASE_URL", "")}\"")
        buildConfigField("String", "SUPABASE_KEY", "\"${localProps.getProperty("SUPABASE_KEY", "")}\"")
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

    buildFeatures{
        viewBinding = true
        buildConfig = true   // Pertemuan 13: BuildConfig.SUPABASE_URL & SUPABASE_KEY
    }
}

dependencies {
    implementation(libs.androidx.activity.ktx)
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.constraintlayout)
    implementation(libs.androidx.core.ktx)
    implementation(libs.material)
    implementation(libs.androidx.biometric)   // Fitur 1: login sidik jari
    implementation(libs.mpandroidchart)       // Fitur 2: grafik premi
    implementation(libs.androidx.recyclerview) // Pertemuan 11: RecyclerView
    implementation(libs.androidx.viewpager2)   // Pertemuan 11: On Board Screen
    implementation(libs.dotsindicator)         // Pertemuan 11: titik indikator onboarding
    implementation(libs.retrofit)                     // Pertemuan 13: REST API Supabase
    implementation(libs.retrofit.converter.gson)      // Pertemuan 13: JSON <-> data class
    implementation(libs.kotlinx.coroutines.android)   // Pertemuan 13: suspend function
    implementation(libs.zxing.core)                   // Pertemuan 14: generate QR kartu pemanen
    implementation(libs.androidx.camera.camera2)      // Pertemuan 14: CameraX untuk scan QR
    implementation(libs.androidx.camera.lifecycle)
    implementation(libs.androidx.camera.view)
    implementation(libs.mlkit.barcode.scanning)       // Pertemuan 14: ML Kit baca QR (offline)
    implementation(libs.androidx.lifecycle.viewmodel.ktx) // State Management: ViewModel
    implementation(libs.androidx.lifecycle.livedata.ktx)  // State Management: LiveData
    implementation(libs.androidx.fragment.ktx)            // by viewModels() di Fragment
    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
}