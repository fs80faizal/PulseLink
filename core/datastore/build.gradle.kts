plugins { alias(libs.plugins.android.library) }
android {
    namespace = "com.pulselink.datastore"
    compileSdk { version = release(37) }
    defaultConfig { minSdk = 26; testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner" }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
}
dependencies {
    implementation(project(":domain"))
    implementation(libs.datastore.preferences)
    implementation(libs.javax.inject)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.coroutines.test)
}
