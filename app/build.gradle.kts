plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

android {
    namespace = "dte.masteriot.accessiblebus"
    compileSdk = 37

    defaultConfig {
        applicationId = "dte.masteriot.accessiblebus"
        minSdk = 24
        targetSdk = 35
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        // Default laboratory: the laptop that runs docker compose and shares its Wi-Fi hotspot,
        // where Windows always takes 192.168.137.1. Preferences can change it (apply on restart).
        // Other defaults at build time, e.g. USB with adb reverse:
        // ./gradlew installDebug -PapiBaseUrl=http://127.0.0.1:8000/ -PmqttBroker=tcp://127.0.0.1:1883
        // -PuseSampleApi=true runs on assets/samples, with no laboratory.
        val useSampleApi = (project.findProperty("useSampleApi") as String?) ?: "false"
        val apiBaseUrl = (project.findProperty("apiBaseUrl") as String?) ?: "http://192.168.137.1:8000/"
        buildConfigField("boolean", "USE_SAMPLE_API", useSampleApi)
        buildConfigField("String", "API_BASE_URL", "\"$apiBaseUrl\"")
        buildConfigField("String", "API_TOKEN", "\"demo-pasajero-1\"")
        val mqttBroker = (project.findProperty("mqttBroker") as String?) ?: "tcp://192.168.137.1:1883"
        buildConfigField("String", "MQTT_BROKER", "\"$mqttBroker\"")
        // Broker that asks for a password (deploy/public): -PmqttUsername=app -PmqttPassword=...
        // or the same keys in ~/.gradle/gradle.properties, never in the repository. Empty, the
        // client connects without credentials, as the laboratory broker expects.
        val mqttUsername = (project.findProperty("mqttUsername") as String?) ?: ""
        val mqttPassword = (project.findProperty("mqttPassword") as String?) ?: ""
        buildConfigField("String", "MQTT_USERNAME", "\"$mqttUsername\"")
        buildConfigField("String", "MQTT_PASSWORD", "\"$mqttPassword\"")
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
    buildFeatures {
        compose = true
        buildConfig = true
    }
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.okhttp.mockwebserver)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)
    implementation(libs.androidx.compose.material.icons.extended)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.retrofit)
    implementation(libs.retrofit.converter.kotlinx.serialization)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.ktor.client.core)
    implementation(platform(libs.mqtt.client.bom))
    implementation(libs.mqtt.client.core)
    implementation(libs.mqtt.client.transport.tcp)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.osmdroid.android)
}