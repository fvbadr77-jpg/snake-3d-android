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
        val playKey = providers.gradleProperty("snakePlayLicenseKey").orElse("").get()
        require(playKey.matches(Regex("[A-Za-z0-9+/=]*")))
        buildConfigField("String", "SNAKE_PLAY_LICENSE_KEY", 34.toChar() + playKey + 34.toChar())
        val chatUrl = providers.gradleProperty("snakeChatUrl").orElse("").get()
        require(chatUrl.isEmpty() || chatUrl.matches(Regex("https://[A-Za-z0-9./_:-]+")))
        buildConfigField("String", "SNAKE_CHAT_URL", 34.toChar() + chatUrl + 34.toChar())
        versionCode = 9
        versionName = "1.8.0"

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
