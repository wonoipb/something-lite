plugins { id("com.android.application") }
android {
    namespace = "com.somethinglite.launcher"
    compileSdk = 36
    defaultConfig {
        applicationId = "com.somethinglite.launcher"
        minSdk = 33
        targetSdk = 36
        versionCode = 3
        versionName = "1.0.2"
        testInstrumentationRunner = "com.somethinglite.launcher.Gestures"
    }
    testBuildType = "release"
    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
            signingConfig = signingConfigs.getByName("debug")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}
// No libraries on purpose: the whole launcher is plain Android views.
dependencies { testImplementation("junit:junit:4.13.2") }
