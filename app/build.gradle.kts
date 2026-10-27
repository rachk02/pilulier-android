import java.util.Properties

/*
 * La clé de signature des versions publiées vit hors du dépôt : keystore.properties (ignoré par git)
 * donne le chemin du fichier .jks, son mot de passe et l'alias. Sans lui, la version publiée se
 * construit sans signature. Perdre cette clé, c'est ne plus pouvoir publier de mise à jour : Android
 * refuse d'installer par-dessus une application signée par une autre clé.
 */
val signature = rootProject.file("keystore.properties").takeIf { it.isFile }?.let { f ->
    Properties().apply { f.inputStream().use(::load) }
}

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
    alias(libs.plugins.kotlin.serialization)
}

android {
    namespace = "com.rachk02.pilulier"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.rachk02.pilulier"
        minSdk = 26
        targetSdk = 37
        versionCode = 9
        versionName = "1.5.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    signingConfigs {
        if (signature != null) create("publication") {
            storeFile = rootProject.file(signature.getProperty("fichier"))
            storePassword = signature.getProperty("motDePasse")
            keyAlias = signature.getProperty("alias")
            keyPassword = signature.getProperty("motDePasseCle") ?: signature.getProperty("motDePasse")
        }
    }

    buildTypes {
        /* La version d'essai s'installe à côté de la vraie, jamais à sa place : un autre identifiant,
           donc ses propres données. Les tests sur le téléphone ne touchent pas au carnet de l'utilisateur. */
        debug {
            applicationIdSuffix = ".essai"
        }
        release {
            if (signature != null) signingConfig = signingConfigs.getByName("publication")
            /* Optimisation sur toute l'application. Limitée à quelques paquets (packageScope, réglage du
               modèle de projet), elle laissait une classe de l'application hériter d'une classe Kotlin
               rendue inaccessible : la version publiée plantait au lancement (IllegalAccessError). */
            optimization {
                enable = true
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        compose = true
        /* BuildConfig.DEBUG : le relais local des essais n'est accepté que dans la version d'essai. */
        buildConfig = true
    }
}

/* Le schéma de la base est versionné : chaque migration future se vérifie contre lui. */
ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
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
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)
    implementation(libs.kotlinx.serialization.json)
    /* Le QR de la fiche d'urgence : Java pur, aucun appel réseau. */
    implementation(libs.zxing.core)
    testImplementation(libs.junit)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)
}