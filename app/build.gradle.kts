import groovy.json.JsonOutput
import groovy.json.JsonSlurper
import org.gradle.api.DefaultTask
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.tasks.InputDirectory
import org.gradle.api.tasks.OutputDirectory
import org.gradle.api.tasks.TaskAction
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import java.time.Instant

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

abstract class GenerateCatalogAssetTask : DefaultTask() {
    @get:InputDirectory
    abstract val catalogDataDir: DirectoryProperty

    @get:OutputDirectory
    abstract val outputAssetsDir: DirectoryProperty

    @TaskAction
    fun generate() {
        val dataDir = catalogDataDir.get().asFile
        val outDir = outputAssetsDir.get().asFile
        outDir.mkdirs()

        val slurper = JsonSlurper()
        val mounts = mutableListOf<Any>()
        val cameras = mutableListOf<Any>()
        val lenses = mutableListOf<Any>()
        val adapters = mutableListOf<Any>()
        val phoneCalibrations = mutableListOf<Any>()
        val cameraExposureProfiles = mutableListOf<Any>()

        dataDir.walkTopDown()
            .filter { it.isFile && it.extension == "json" }
            .sortedBy { it.path }
            .forEach { file ->
                @Suppress("UNCHECKED_CAST")
                val obj = slurper.parse(file, "UTF-8") as Map<String, Any?>
                when (val kind = obj["kind"] as? String) {
                    "mount" -> mounts += obj
                    "camera" -> cameras += obj
                    "lens" -> lenses += obj
                    "adapter" -> adapters += obj
                    "phone-calibration" -> phoneCalibrations += obj
                    "camera-exposure-profile" -> cameraExposureProfiles += obj
                    else -> error("kind desconocido en ${file.absolutePath}: $kind")
                }
            }

        val bundle = linkedMapOf(
            "schemaVersion" to 1,
            "generatedAt" to Instant.now().toString(),
            "mounts" to mounts,
            "cameras" to cameras,
            "lenses" to lenses,
            "adapters" to adapters,
            "phoneCalibrations" to phoneCalibrations,
            "cameraExposureProfiles" to cameraExposureProfiles,
        )

        val target = outDir.resolve("catalog-bundle.json")
        target.writeText(JsonOutput.toJson(bundle), Charsets.UTF_8)
        logger.lifecycle(
            "Catalog bundle generado: ${cameras.size} cámaras, ${lenses.size} lentes, " +
                "${mounts.size} monturas, ${adapters.size} adaptadores -> ${target.absolutePath}"
        )
    }
}

val generateCatalogAsset = tasks.register<GenerateCatalogAssetTask>("generateCatalogAsset") {
    catalogDataDir.set(rootProject.layout.projectDirectory.dir("catalog/data"))
    outputAssetsDir.set(layout.buildDirectory.dir("generated/assets/catalog"))
}

android {
    namespace = "io.scenecapture.app"
    compileSdk = 36

    defaultConfig {
        applicationId = "io.scenecapture.app"
        minSdk = 29
        targetSdk = 36
        versionCode = 12
        versionName = "0.6.1"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    flavorDimensions += "distribution"
    productFlavors {
        create("foss") {
            dimension = "distribution"
            applicationIdSuffix = ".foss"
            versionNameSuffix = "-foss"
            buildConfigField("Boolean", "ALLOW_PROPRIETARY_DEPTH", "false")
        }
        create("full") {
            dimension = "distribution"
            versionNameSuffix = "-full"
            buildConfigField("Boolean", "ALLOW_PROPRIETARY_DEPTH", "true")
        }
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

androidComponents {
    onVariants { variant ->
        variant.sources.assets?.addGeneratedSourceDirectory(
            generateCatalogAsset,
            GenerateCatalogAssetTask::outputAssetsDir,
        )
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

dependencies {
    implementation(project(":camera:hal"))
    implementation(project(":core:optics"))
    implementation(project(":core:exposure"))
    implementation(project(":core:astro"))
    implementation(project(":core:vision"))
    implementation(project(":core:catalog"))
    implementation(project(":core:thermal"))
    implementation(project(":core:data"))
    implementation(project(":render:gl"))

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.kotlinx.coroutines.android)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    debugImplementation(libs.androidx.compose.ui.tooling)

    testImplementation(libs.junit)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.test.espresso.core)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
}
