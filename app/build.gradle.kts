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
        versionCode = 1
        versionName = "0.1"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
    implementation("net.sf.biweekly:biweekly:0.6.8") {
        // Peak reads text iCalendar files. The optional JSON and XML bindings are unused.
        exclude(group = "com.fasterxml.jackson.core")
    }
    testImplementation("junit:junit:4.13.2")
    androidTestImplementation("androidx.test.ext:junit:1.3.0")
    androidTestImplementation("androidx.test:runner:1.7.0")
}
