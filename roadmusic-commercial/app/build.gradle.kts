plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}
android {
    namespace = "cl.roadmusic"
    compileSdk = 35
    defaultConfig {
        applicationId = "cl.roadmusic"
        minSdk = 26
        targetSdk = 35
        versionCode = 2
        versionName = "1.0.1-local-player"
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}
dependencies {
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.media3:media3-common:1.4.1")
    implementation("androidx.media3:media3-session:1.4.1")
    implementation("androidx.media3:media3-exoplayer:1.4.1")
    testImplementation("junit:junit:4.13.2")
}
