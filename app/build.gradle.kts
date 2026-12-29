import com.android.build.api.instrumentation.*
import org.objectweb.asm.ClassVisitor
import org.objectweb.asm.MethodVisitor
import org.objectweb.asm.Opcodes

plugins {
 id("com.android.application") version "8.11.1"
 id("org.jetbrains.kotlin.android") version "2.1.20"
 id("org.jetbrains.kotlin.plugin.compose") version "2.1.20"
 id("com.google.devtools.ksp") version "2.1.20-1.0.32"
}
// Amazon Appstore SDK 3.0.9 ships Java 8 control flow without complete stack maps.
// Let AGP compute verifier frames against the Android classpath. Pass instructions
// through untouched. Wrapping the method visitor prevents ASM's raw-copy shortcut.
abstract class AmazonVerifierFrames : AsmClassVisitorFactory<InstrumentationParameters.None> {
 override fun isInstrumentable(classData: ClassData) =
  classData.className.startsWith("com.amazon.")

 override fun createClassVisitor(classContext: ClassContext, nextClassVisitor: ClassVisitor) =
  object : ClassVisitor(Opcodes.ASM9, nextClassVisitor) {
   override fun visitMethod(access: Int, name: String, descriptor: String,
                            signature: String?, exceptions: Array<out String>?): MethodVisitor? {
    val output = super.visitMethod(access, name, descriptor, signature, exceptions) ?: return null
    return object : MethodVisitor(Opcodes.ASM9, output) {}
   }
  }
}

androidComponents {
 // D8 also verifies the dependency when building a fresh debug APK.
 onVariants(selector().all()) { variant ->
  variant.instrumentation.transformClassesWith(AmazonVerifierFrames::class.java, InstrumentationScope.ALL) {}
  variant.instrumentation.setAsmFramesComputationMode(FramesComputationMode.COMPUTE_FRAMES_FOR_INSTRUMENTED_CLASSES)
 }
}

// Keep older 32-bit Fire devices on an explicitly separate 4 KiB build.
val legacy32 = providers.gradleProperty("legacy32").orNull == "true"
if (legacy32) layout.buildDirectory.set(layout.projectDirectory.dir("build/legacy32"))
android {
 namespace="com.presentavio"
 compileSdk=36
 defaultConfig {
  applicationId="com.presentavio.studio"
  minSdk=26
  ndk { abiFilters += if (legacy32) listOf("armeabi-v7a","x86") else listOf("x86_64","arm64-v8a") }
  targetSdk=36
  versionCode=if (legacy32) 14 else 16
  versionName=if (legacy32) "1.2.6-legacy32" else "1.2.6"
  testInstrumentationRunner="androidx.test.runner.AndroidJUnitRunner"
 }
 sourceSets["main"].assets.srcDir("speech")
 androidResources { noCompress += "zip" }
 buildTypes {
  getByName("release") {
   isMinifyEnabled = true
   proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
  }
 }
 buildFeatures { compose=true; buildConfig=true }
 compileOptions { sourceCompatibility=JavaVersion.VERSION_17; targetCompatibility=JavaVersion.VERSION_17 }
}
ksp { arg("room.schemaLocation", "$projectDir/schemas") }
dependencies {
 runtimeOnly(files("libs/commons-lang3.jar"))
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



