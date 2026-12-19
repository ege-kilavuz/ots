import org.jetbrains.compose.desktop.application.dsl.TargetFormat
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlinMultiplatform)
    alias(libs.plugins.androidApplication)
    alias(libs.plugins.jetbrainsCompose)
    alias(libs.plugins.composeCompiler)
}

kotlin {
    androidTarget {
        compilerOptions {
            jvmTarget.set(JvmTarget.JVM_17)
        }
    }

    jvm("desktop") {
        compilerOptions {
            jvmTarget.set(JvmTarget.JVM_17)
        }
    }

    sourceSets {
        // Android ve masaüstü aynı JVM kaynak kümesini paylaşır: tüm uygulama
        // kodu (veri, servisler, arayüz) burada; yalnızca bildirim, fotoğraf
        // seçici ve giriş noktaları platforma özel.
        val commonMain by getting
        val jvmCommonMain by creating {
            dependsOn(commonMain)
            dependencies {
                implementation(compose.runtime)
                implementation(compose.foundation)
                implementation(compose.material3)
                implementation(compose.materialIconsExtended)
                implementation(compose.ui)
                implementation(libs.kotlinx.coroutines.core)
                implementation(libs.kotlinx.serialization.json)
                implementation(libs.okhttp)
            }
        }
        val androidMain by getting {
            dependsOn(jvmCommonMain)
            dependencies {
                implementation(libs.androidx.activity.compose)
                implementation(libs.androidx.core.ktx)
                implementation(libs.kotlinx.coroutines.android)
            }
        }
        val desktopMain by getting {
            dependsOn(jvmCommonMain)
            dependencies {
                implementation(compose.desktop.currentOs)
                implementation(libs.kotlinx.coroutines.swing)
            }
        }
        val desktopTest by getting {
            dependencies {
                implementation(kotlin("test"))
            }
        }
    }
}

android {
    namespace = "com.example.proje"
    compileSdk = libs.versions.android.compileSdk.get().toInt()

    defaultConfig {
        applicationId = "com.example.proje"
        minSdk = libs.versions.android.minSdk.get().toInt()
        targetSdk = libs.versions.android.targetSdk.get().toInt()
        versionCode = 4
        versionName = "1.0.3"
    }

    sourceSets["main"].manifest.srcFile("src/androidMain/AndroidManifest.xml")
    sourceSets["main"].res.srcDirs("src/androidMain/res")

    compileOptions {
        // java.time API'si eski Android sürümlerinde de çalışsın diye.
        isCoreLibraryDesugaringEnabled = true
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }

    signingConfigs {
        // Güncelleme APK'larının mevcut kurulumun üzerine kurulabilmesi için
        // tüm debug/CI derlemeleri sabit bir anahtarla imzalanır. Bu anahtar
        // yalnızca herkese açık debug güncellemeleri içindir; mağaza sürümü
        // için ayrı bir imzalama anahtarı kullanılmalıdır.
        create("otsUpdate") {
            storeFile = rootProject.file("signing/ots-ci-update.jks")
            storePassword = "ots-ci-update"
            keyAlias = "ots-ci"
            keyPassword = "ots-ci-update"
        }
    }

    buildTypes {
        debug {
            signingConfig = signingConfigs.getByName("otsUpdate")
        }
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName("otsUpdate")
        }
    }
}

dependencies {
    coreLibraryDesugaring("com.android.tools:desugar_jdk_libs:2.1.4")
}

compose.desktop {
    application {
        mainClass = "com.example.proje.MainKt"

        nativeDistributions {
            targetFormats(TargetFormat.Msi, TargetFormat.Exe)
            packageName = "OTS"
            packageVersion = "1.0.3"
            description = "ÖTS – Ödev Takip Sistemi"
            vendor = "ÖTS"
        }
    }
}
