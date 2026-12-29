import com.android.build.api.artifact.SingleArtifact
import java.util.zip.ZipFile

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}
android {
    namespace = "dev.growbox.ppfd"
    compileSdk = 36
    defaultConfig {
        applicationId = "dev.growbox.ppfd"
        minSdk = 24
        targetSdk = 36
        versionCode = (System.getenv("VERSION_CODE") ?: "1").toInt()
        versionName = System.getenv("VERSION_NAME") ?: "1.0"
    }
    signingConfigs {
        // The key of the GitHub releases. Only the home flavor is signed with it.
        create("release") {
            val ks = System.getenv("KEYSTORE_FILE")
            if (ks != null) {
                storeFile = file(ks)
                storePassword = System.getenv("KEYSTORE_PASSWORD")
                keyAlias = "release"
                keyPassword = System.getenv("KEYSTORE_PASSWORD")
            }
        }
        // A separate Google Play upload key, for the store flavor only.
        create("upload") {
            val ks = System.getenv("UPLOAD_KEYSTORE_FILE")
            if (ks != null) {
                storeFile = file(ks)
                storePassword = System.getenv("UPLOAD_KEYSTORE_PASSWORD")
                keyAlias = System.getenv("UPLOAD_KEY_ALIAS") ?: "upload"
                keyPassword = System.getenv("UPLOAD_KEY_PASSWORD") ?: System.getenv("UPLOAD_KEYSTORE_PASSWORD")
            }
        }
    }
    flavorDimensions += "distribution"
    productFlavors {
        // Release signing is set per flavor, not on the release build type, which would override it.
        // Debug builds keep the debug key. Without a key file the release output is left unsigned.
        // The app as released on GitHub, with the staged guide in src/home.
        create("home") {
            dimension = "distribution"
            if (System.getenv("KEYSTORE_FILE") != null) signingConfig = signingConfigs.getByName("release")
        }
        // Google Play: nothing from src/home is compiled or packaged.
        create("store") {
            dimension = "distribution"
            // Chosen by the owner on 2026-12-27. It is permanent after the first Google Play upload.
            applicationId = "pl.swiatloroslin.app"
            if (System.getenv("UPLOAD_KEYSTORE_FILE") != null) signingConfig = signingConfigs.getByName("upload")
        }
    }
    buildTypes {
        debug {
            // Adds createHomeDebugUnitTestCoverageReport (JaCoCo XML and HTML), as CI and the README use.
            enableUnitTestCoverage = true
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            // No rules of our own: nothing in the app is looked up by reflection, and the libraries bring theirs.
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
        }
    }
    buildFeatures {
        compose = true
    }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    kotlinOptions { jvmTarget = "17" }
    testOptions {
        unitTests {
            isIncludeAndroidResources = true
            all {
                // Each variant's tests take minutes of Robolectric; two JVMs on a 4-core CI runner.
                it.maxParallelForks = (Runtime.getRuntime().availableProcessors() / 2).coerceIn(1, 4)
                it.extensions.configure<JacocoTaskExtension> {
                    // Robolectric loads app classes without a code location; JaCoCo skips those by default.
                    isIncludeNoLocationClasses = true
                    excludes = listOf("jdk.internal.*")
                }
            }
        }
    }
}

/** Fails when a store APK or bundle holds cannabis content, in any entry, as UTF-8 or UTF-16 text. */
abstract class CheckStoreContent : DefaultTask() {
    @get:InputFiles
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val packages: ConfigurableFileCollection

    @TaskAction
    fun scan() {
        // Not Compose's "indication", "indicator" or "PathComponent".
        val indica = "indica(?![a-z])"
        // Upper case only, as it is written: three letters turn up by chance in compiled code and pixels.
        val thc = "(?<![A-Za-z])THC(?![A-Za-z])"
        val forbidden = listOf(
            // Not the Portuguese "desativado" in library translations.
            "cannabis", "marihuan", "marijuana", "autoflower", "(?<![a-z])sativa", indica, thc,
            // "Konopie cięciwne" is the Polish name for the bowstring hemp fibre of the snake plant.
            "konop(?!ie cięciwne)",
            // Stage names and ids used only by the staged guide.
            // "Jedna siewka" is the one surviving seedling in the orchid's history.
            "(?<!jedna )siewka", "kiełkowanie", "wegetacja", "wczesne kwitnienie", "wcz\\. kwitnienie", "późne kwitn",
            "mateczna", "klon / ukorzenianie", "seedling", "vegetative", "early_flowering", "late_flowering",
        ).map { Regex(it) }
        val apks = packages.files.flatMap { it.walk() }.filter { it.extension == "apk" || it.extension == "aab" }
        if (apks.isEmpty()) throw GradleException("No APK or bundle to check in ${packages.files}")
        val hits = mutableListOf<String>()
        for (apk in apks) {
            ZipFile(apk).use { zip ->
                for (entry in zip.entries()) {
                    val bytes = zip.getInputStream(entry).readBytes()
                    val texts = listOf(
                        entry.name,
                        String(bytes, Charsets.UTF_8),
                        String(bytes, Charsets.UTF_16LE),
                        String(bytes.drop(1).toByteArray(), Charsets.UTF_16LE),
                    )
                    val lowercased = texts.map { it.lowercase() }
                    val image = entry.name.endsWith(".webp") || entry.name.endsWith(".png")
                    forbidden
                        .filterNot { image && it.pattern == thc }
                        // Galician and Portuguese "indica" in the libraries' translated strings.
                        // A bundle keeps the same resource table as base/resources.pb.
                        .filterNot {
                            (entry.name == "resources.arsc" || entry.name == "base/resources.pb") && it.pattern == indica
                        }
                        .filter { term -> (if (term.pattern == thc) texts else lowercased).any { term.containsMatchIn(it) } }
                        .forEach { hits += "${apk.name}: ${entry.name}: ${it.pattern}" }
                }
            }
        }
        if (hits.isNotEmpty()) throw GradleException("Cannabis content in the store package:\n" + hits.joinToString("\n"))
        logger.lifecycle("Store content check passed: ${apks.joinToString { it.name }}")
    }
}

androidComponents {
    onVariants(selector().withFlavor("distribution" to "store")) { variant ->
        val name = variant.name.replaceFirstChar { it.uppercase() }
        val check = tasks.register<CheckStoreContent>("check${name}Content") {
            packages.from(variant.artifacts.get(SingleArtifact.APK))
        }
        val bundleCheck = tasks.register<CheckStoreContent>("check${name}BundleContent") {
            packages.from(variant.artifacts.get(SingleArtifact.BUNDLE))
        }
        tasks.matching { it.name == "bundle$name" }.configureEach { finalizedBy(bundleCheck) }
        tasks.matching { it.name == "assemble$name" }.configureEach { finalizedBy(check) }
        tasks.matching { it.name == "check" }.configureEach { dependsOn(check) }
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.12.01")
    implementation(composeBom)
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-core")

    debugImplementation("androidx.compose.ui:ui-tooling")

    debugImplementation("androidx.compose.ui:ui-test-manifest")

    testImplementation("junit:junit:4.13.2")
    testImplementation("org.robolectric:robolectric:4.18.1")
    testImplementation(composeBom)
    testImplementation("androidx.compose.ui:ui-test-junit4")
}
