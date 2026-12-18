plugins {
    id("com.android.application")
}

android {
    namespace = "com.peakcalendar.app"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.peakcalendar.app"
        minSdk = 26
        targetSdk = 36
        versionCode = 16
        versionName = "0.2.14"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    val uploadFile = providers.environmentVariable("PEAK_UPLOAD_STORE").orNull
    if (!uploadFile.isNullOrBlank()) {
        val upload = signingConfigs.create("upload") {
            storeFile = file(uploadFile)
            keyAlias = providers.environmentVariable("PEAK_UPLOAD_ALIAS").get()
            storePassword = providers.environmentVariable("PEAK_UPLOAD_PASSWORD").get()
            keyPassword = providers.environmentVariable("PEAK_KEY_PASSWORD").orNull ?: storePassword
        }
        buildTypes.getByName("release").signingConfig = upload
    }

    buildFeatures { buildConfig = true }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
    implementation("androidx.exifinterface:exifinterface:1.4.2")
    implementation("net.sf.biweekly:biweekly:0.6.8") {
        // Peak reads text iCalendar files. The optional JSON and XML bindings are unused.
        exclude(group = "com.fasterxml.jackson.core")
    }
    testImplementation("junit:junit:4.13.2")
    androidTestImplementation("androidx.test.ext:junit:1.3.0")
    androidTestImplementation("androidx.test:runner:1.7.0")
}
