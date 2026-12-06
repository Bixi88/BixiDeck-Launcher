import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "com.example.decklauncher"
    compileSdk = 37

    // Numero build: in CI è il numero dell'esecuzione GitHub (cresce a ogni build, coincide col tag "build-N").
    val buildNumber = System.getenv("GITHUB_RUN_NUMBER")?.toIntOrNull() ?: 0

    defaultConfig {
        applicationId = "com.example.decklauncher"
        minSdk = 26
        targetSdk = 37
        versionCode = if (buildNumber > 0) buildNumber else 1
        versionName = "1.0.$buildNumber"
        buildConfigField("int", "BUILD_NUMBER", buildNumber.toString())
        // Data della build (fuso orario italiano), mostrata in Preferenze > Aggiornamenti e in Informazioni.
        val buildDate = LocalDate.now(ZoneId.of("Europe/Rome"))
            .format(DateTimeFormatter.ofPattern("dd/MM/yyyy"))
        buildConfigField("String", "BUILD_DATE", "\"$buildDate\"")
        // "utente/repo": in CI lo fornisce GitHub da solo (GITHUB_REPOSITORY), serve per cercare gli aggiornamenti.
        val updateRepo = System.getenv("GITHUB_REPOSITORY") ?: ""
        buildConfigField("String", "UPDATE_REPO", "\"$updateRepo\"")
    }

    // Firma release: chiave FISSA (app/deck-release.jks) così ogni build ha la stessa firma e
    // Android permette di aggiornare sopra la versione già installata senza disinstallare.
    // Se in CI ci sono i secret KEYSTORE_*, usa quelli (stessa chiave per tutte le build!).
    signingConfigs {
        create("release") {
            val envKeystore = System.getenv("KEYSTORE_FILE")
            if (envKeystore != null) {
                storeFile = file(envKeystore)
                storePassword = System.getenv("KEYSTORE_PASSWORD")
                keyAlias = System.getenv("KEY_ALIAS")
                keyPassword = System.getenv("KEY_PASSWORD")
            } else {
                storeFile = file("deck-release.jks")
                storePassword = "deckrelease"
                keyAlias = "deck"
                keyPassword = "deckrelease"
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = signingConfigs.getByName("release")
        }
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    packaging {
        resources.excludes += "/META-INF/{AL2.0,LGPL2.1}"
    }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2026.09.00"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.activity:activity-compose:1.12.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.10.2")
}
