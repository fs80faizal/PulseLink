plugins { alias(libs.plugins.android.library) }
android {
    namespace = "com.pulselink.data"
    compileSdk { version = release(37) }
    defaultConfig { minSdk = 26 }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
}
dependencies {
    implementation(project(":domain"))
    implementation(project(":core:database"))
    implementation(libs.coroutines.core)
    implementation(libs.javax.inject)
    testImplementation(libs.coroutines.test)
    testImplementation(libs.junit)
}
