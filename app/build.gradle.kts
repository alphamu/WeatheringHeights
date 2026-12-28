import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

// The OpenWeather key is never committed: it comes from local.properties or the environment.
val openWeatherKey = rootProject.file("local.properties")
    .takeIf { it.exists() }
    ?.let { file -> Properties().apply { file.inputStream().use(::load) } }
    ?.getProperty("openweather.apiKey")
    ?: providers.environmentVariable("OPENWEATHER_API_KEY").getOrElse("")

android {
    namespace = "com.alimuzaffar.weatherapp"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.alimuzaffar.weatherapp"
        minSdk = 23
        targetSdk = 36
        versionCode = 3
        versionName = "3.0.0"
    }

    flavorDimensions += "app"
    productFlavors {
        // Live data, needs an OpenWeather key.
        create("australia") {
            buildConfigField("String", "OPENWEATHER_API_KEY", "\"${openWeatherKey.trim()}\"")
        }
        // Bundled sample data, needs neither a key nor a network.
        create("mock") {
            applicationIdSuffix = ".mock"
        }
    }

    buildFeatures {
        buildConfig = true
        compose = true
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    testOptions.unitTests.isIncludeAndroidResources = true
}

dependencies {
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.core)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.work)
    implementation(libs.compose.foundation)
    implementation(libs.compose.material3)
    implementation(libs.coroutines.android)
    implementation(libs.okhttp)
    implementation(libs.serialization.json)

    testImplementation(libs.androidx.work.testing)
    testImplementation(libs.compose.ui.test.junit4)
    testImplementation(libs.coroutines.test)
    testImplementation(libs.junit)
    testImplementation(libs.okhttp.mockwebserver)
    testImplementation(libs.robolectric)
    debugImplementation(libs.compose.ui.test.manifest)
}
