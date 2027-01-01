plugins { id("com.android.application"); id("org.jetbrains.kotlin.android") }

android {
    namespace = "com.cabina18"
    compileSdk = 35
    defaultConfig { applicationId = "com.cabina18"; minSdk = 26; targetSdk = 35; versionCode = 13; versionName = "1.11" }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    kotlinOptions { jvmTarget = "17" }
    // Llave propia: las versiones nuevas deben firmarse con la misma para instalarse encima.
    val key = rootProject.file("cabina18.keystore")
    if (key.exists()) signingConfigs.create("own") { storeFile = key; storePassword = "cabina18"; keyAlias = "cabina18"; keyPassword = "cabina18" }
    buildTypes { release { isMinifyEnabled = false; signingConfig = signingConfigs.findByName("own") ?: signingConfigs.getByName("debug") } }
    testOptions { unitTests { isIncludeAndroidResources = true; all { it.maxHeapSize = "3g"; it.systemProperty("robolectric.graphicsMode", "NATIVE") } } }
}

dependencies {
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.robolectric:robolectric:4.16")
}
