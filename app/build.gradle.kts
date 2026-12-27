plugins {
    alias(libs.plugins.android.application)
}

android {
    namespace = "com.NokiaOld.snake"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.NokiaOld.snake"
        minSdk = 24
        targetSdk = 37
        val verificationUrl = providers.gradleProperty("snakeVerificationUrl").orElse("").get()
        require(verificationUrl.isEmpty() || verificationUrl.matches(Regex("https://[A-Za-z0-9./_:-]+")))
        buildConfigField("String", "SNAKE_VERIFICATION_URL", 34.toChar() + verificationUrl + 34.toChar())
        versionCode = 5
        versionName = "1.4"

    }

    buildFeatures {
        buildConfig = true
    }

    buildTypes {
        release {
            optimization {
                enable = true
                packageScope = setOf("androidx.**", "kotlin.**", "kotlinx.**")
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
}

dependencies {
    implementation("com.android.billingclient:billing:8.3.0")
    testImplementation(libs.junit)
}
