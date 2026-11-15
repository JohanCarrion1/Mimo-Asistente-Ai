import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("com.google.devtools.ksp")
}

// BuildConfig values are sourced from android/local.properties so secrets stay
// out of version control (mirrors the web app's .env file).
val localProperties = Properties().apply {
    val file = rootProject.file("local.properties")
    if (file.exists()) file.inputStream().use { load(it) }
}

fun localProp(key: String): String = localProperties.getProperty(key, "")

val versionProperties = Properties().apply {
    rootProject.file("version.properties").inputStream().use { load(it) }
}
val appVersionName = providers.gradleProperty("mimoVersionName")
    .orElse(providers.environmentVariable("MIMO_VERSION_NAME"))
    .getOrElse(versionProperties.getProperty("versionName"))
val appVersionCode = providers.gradleProperty("mimoVersionCode")
    .orElse(providers.environmentVariable("MIMO_VERSION_CODE"))
    .getOrElse(versionProperties.getProperty("versionCode")).toInt()
require(Regex("[0-9]+\\.[0-9]+\\.[0-9]+").matches(appVersionName)) { "Versión inválida: usa major.minor.patch" }
require(appVersionCode in 1..2100000000) { "versionCode fuera del rango Android" }

val signingPath = providers.environmentVariable("MIMO_SIGNING_STORE_FILE").orNull
val signingPassword = providers.environmentVariable("MIMO_SIGNING_STORE_PASSWORD").orNull
val signingAlias = providers.environmentVariable("MIMO_SIGNING_KEY_ALIAS").orNull
val signingKeyPassword = providers.environmentVariable("MIMO_SIGNING_KEY_PASSWORD").orNull
val signingValues = listOf(signingPath, signingPassword, signingAlias, signingKeyPassword)
require(signingValues.all { it == null } || signingValues.all { !it.isNullOrBlank() }) {
    "Configuración de firma incompleta"
}

android {
    namespace = "com.kai.app"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.kai.app"
        val previewBuild = providers.gradleProperty("mimoPreview").orNull == "true"
        if (previewBuild) applicationIdSuffix = ".preview"
        manifestPlaceholders["mimoAppLabel"] = "Mimo"
        minSdk = 26
        targetSdk = 35
        versionCode = appVersionCode
        versionName = appVersionName

        buildConfigField("String", "FIREBASE_API_KEY", "\"${localProp("FIREBASE_API_KEY")}\"")
        buildConfigField("String", "FIREBASE_AUTH_DOMAIN", "\"${localProp("FIREBASE_AUTH_DOMAIN")}\"")
        buildConfigField("String", "FIREBASE_PROJECT_ID", "\"${localProp("FIREBASE_PROJECT_ID")}\"")
        buildConfigField("String", "FIREBASE_STORAGE_BUCKET", "\"${localProp("FIREBASE_STORAGE_BUCKET")}\"")
        buildConfigField("String", "FIREBASE_MESSAGING_SENDER_ID", "\"${localProp("FIREBASE_MESSAGING_SENDER_ID")}\"")
        buildConfigField("String", "FIREBASE_APP_ID", "\"${localProp("FIREBASE_APP_ID")}\"")
        buildConfigField("String", "GOOGLE_WEB_CLIENT_ID", "\"${localProp("GOOGLE_WEB_CLIENT_ID")}\"")
        buildConfigField("String", "GEMINI_API_KEY", "\"${localProp("GEMINI_API_KEY")}\"")
        buildConfigField("String", "SUPABASE_URL", "\"${localProp("SUPABASE_URL")}\"")
        buildConfigField("String", "SUPABASE_ANON_KEY", "\"${localProp("SUPABASE_ANON_KEY")}\"")
    }

    if (signingPath != null) {
        signingConfigs.getByName("debug") {
            storeFile = file(signingPath)
            storePassword = signingPassword
            keyAlias = signingAlias
            keyPassword = signingKeyPassword
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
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

    testOptions {
        unitTests.isIncludeAndroidResources = true
        unitTests.all {
            it.testLogging {
                exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL
                showStandardStreams = true
            }
        }
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.12.01")
    implementation(composeBom)
    androidTestImplementation(composeBom)

    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    implementation("androidx.lifecycle:lifecycle-service:2.8.7")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("androidx.navigation:navigation-compose:2.8.5")

    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    debugImplementation("androidx.compose.ui:ui-tooling")

    // Firebase Auth (Google + email), configured manually like src/firebase.ts.
    implementation(platform("com.google.firebase:firebase-bom:33.7.0"))
    implementation("com.google.firebase:firebase-auth")

    // Google Sign-In via Credential Manager.
    implementation("androidx.credentials:credentials:1.3.0")
    implementation("androidx.credentials:credentials-play-services-auth:1.3.0")
    implementation("com.google.android.libraries.identity.googleid:googleid:1.1.0")

    // Networking for the Gemini "askKai" call.
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("com.google.code.gson:gson:2.11.0")

    // Supabase (kept for parity with the web app, optional at runtime).
    implementation("io.github.jan-tennert.supabase:postgrest-kt:3.0.3")
    implementation("io.github.jan-tennert.supabase:auth-kt:3.0.3")
    implementation("io.ktor:ktor-client-okhttp:3.0.2")

    // Local conversation history (Room / SQLite).
    implementation("androidx.room:room-runtime:2.6.1")
    implementation("androidx.room:room-ktx:2.6.1")
    ksp("androidx.room:room-compiler:2.6.1")

    // Real cold-start splash screen.
    implementation("androidx.core:core-splashscreen:1.0.1")

    testImplementation("junit:junit:4.13.2")
    testImplementation("com.squareup.okhttp3:mockwebserver:4.12.0")
    testImplementation("org.robolectric:robolectric:4.14.1")
    testImplementation("androidx.compose.ui:ui-test-junit4")
    androidTestImplementation("androidx.test.ext:junit:1.2.1")
    androidTestImplementation("androidx.test.espresso:espresso-core:3.6.1")
    androidTestImplementation("androidx.compose.ui:ui-test-junit4")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
}


// Never silently replace the signing identity with an automatically generated key.
tasks.matching { it.name == "validateSigningDebug" }.configureEach {
    doFirst {
        check(signingPath != null || providers.gradleProperty("allowEphemeralDebugSigning").orNull == "true") {
            "Falta la clave permanente de Mimo. Configura MIMO_SIGNING_*; para pruebas locales aisladas usa -PallowEphemeralDebugSigning=true."
        }
    }
}
