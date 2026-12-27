plugins {
    id("com.android.application")
}

android {
    namespace = "com.gooseco.thechancer"
    compileSdk = 37

    defaultConfig {
        applicationId = "com.gooseco.thechancer"
        minSdk = 24
        targetSdk = 36
        versionCode = 1
        versionName = "0.1.0"

        manifestPlaceholders["appLabel"] = "The Chancer"

        // -PtestBuild=true (the Test APK workflow): a separate app, "The Chancer
        // Test", that installs next to a future Google Play version.
        if (providers.gradleProperty("testBuild").orNull == "true") {
            applicationIdSuffix = ".test"
            manifestPlaceholders["appLabel"] = "The Chancer Test"
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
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

    buildFeatures {
        viewBinding = true
        buildConfig = true
    }

    testOptions {
        unitTests.all {
            it.testLogging {
                exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL
            }
        }
    }
}

base {
    archivesName.set("the-chancer-${android.defaultConfig.versionName}")
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.19.1")
    implementation("androidx.appcompat:appcompat:1.8.0")
    implementation("androidx.activity:activity-ktx:1.13.0")
    implementation("com.google.android.material:material:1.13.0")
    implementation("androidx.recyclerview:recyclerview:1.4.0")

    testImplementation("junit:junit:4.13.2")
}
