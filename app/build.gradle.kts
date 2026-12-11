import java.net.URI
plugins { id("com.android.application"); id("org.jetbrains.kotlin.android") }
val sampleBackendUrl = providers.gradleProperty("sampleBackendUrl").orElse("https://YOUR-SAMPLE-BACKEND.example").get()
require(URI(sampleBackendUrl).scheme == "https") { "Use an HTTPS sample backend" }
android {
 namespace = "com.smartbook.samples.android"
 compileSdk = 35
 defaultConfig {
  applicationId = "com.smartbook.samples.android"
  minSdk = 24
  targetSdk = 35
  versionCode = 1
  versionName = "0.1.0"
  buildConfigField("String", "BACKEND_URL", "\"$sampleBackendUrl\"")
 }
 buildFeatures { buildConfig = true }
 compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
 kotlinOptions { jvmTarget = "17" }
}
