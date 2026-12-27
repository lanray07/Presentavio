plugins {
 id("com.android.application") version "8.11.1"
 id("org.jetbrains.kotlin.android") version "2.1.20"
 id("org.jetbrains.kotlin.plugin.compose") version "2.1.20"
 id("com.google.devtools.ksp") version "2.1.20-1.0.32"
}
android {
 namespace="com.presentavio"
 compileSdk=36
 defaultConfig {
  applicationId="com.presentavio.studio"
  minSdk=26
  ndk { abiFilters += listOf("x86_64","arm64-v8a","armeabi-v7a","x86") }
  targetSdk=36
  versionCode=2
  versionName="1.1.0"
  testInstrumentationRunner="androidx.test.runner.AndroidJUnitRunner"
 }
 sourceSets["main"].assets.srcDir("speech")
 androidResources { noCompress += "zip" }
 buildFeatures { compose=true; buildConfig=true }
 compileOptions { sourceCompatibility=JavaVersion.VERSION_17; targetCompatibility=JavaVersion.VERSION_17 }
}
ksp { arg("room.schemaLocation", "$projectDir/schemas") }
dependencies {
 implementation(files("libs/vosk.aar","libs/jna.aar"))
 implementation("androidx.compose.material:material-icons-core-android:1.7.8")
 implementation("androidx.datastore:datastore-preferences-android:1.1.7")
 androidTestImplementation("androidx.test.ext:junit:1.2.1")
 androidTestImplementation("androidx.compose.ui:ui-test-junit4:1.8.3")
 implementation(platform("androidx.compose:compose-bom:2025.06.01"))
 implementation("androidx.compose.material3:material3")
 implementation("androidx.activity:activity-compose:1.10.1")
 implementation("androidx.room:room-ktx:2.6.1")
 ksp("androidx.room:room-compiler:2.6.1")
 implementation("com.amazon.device:amazon-appstore-sdk:3.0.9")
 testImplementation("junit:junit:4.13.2")
}



