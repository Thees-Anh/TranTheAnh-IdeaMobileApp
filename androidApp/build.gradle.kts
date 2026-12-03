import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import java.util.Properties
import java.util.Base64
import java.net.URI
import java.nio.file.Files
import java.io.File
import java.security.cert.CertificateFactory
import java.security.cert.X509Certificate

plugins {
    alias(libs.plugins.androidApplication)
    alias(libs.plugins.composeCompiler)
}

// Firebase Crashlytics is active only when androidApp/google-services.json exists (git-ignored;
// CI restores it from a secret). Without it the app builds and runs with crash reporting off.
val firebaseConfigured = file("google-services.json").isFile
if (firebaseConfigured) {
    apply(plugin = "com.google.gms.google-services")
    apply(plugin = "com.google.firebase.crashlytics")
}

val localSettings = Properties().apply {
    val file = rootProject.file("local.properties")
    if (file.exists()) file.inputStream().use { load(it) }
}
fun publicSetting(name: String): String = providers.environmentVariable(name)
    .orElse(providers.gradleProperty(name)).getOrElse(localSettings.getProperty(name, ""))
fun quoted(value: String) = "\"" + value.replace("\\", "\\\\").replace("\"", "\\\"")
    .replace("\n", "\\n").replace("\r", "\\r") + "\""
val supabaseUrl = publicSetting("SUPABASE_URL")
val supabaseKey = publicSetting("SUPABASE_PUBLISHABLE_KEY").ifBlank { publicSetting("SUPABASE_ANON_KEY") }
// Public legal pages (Google Play User Data and account-deletion policies). Shown in the app.
val privacyPolicyUrl = publicSetting("PAWQUEST_PRIVACY_POLICY_URL")
val accountDeletionUrl = publicSetting("PAWQUEST_ACCOUNT_DELETION_URL")
// Optional public development CA, scoped to this project's exact HTTPS host in DEBUG only.
// No certificate/private key is committed; release builds keep Android's normal system trust.
val developmentCaPath = publicSetting("PAWQUEST_DEBUG_CA_CERT")
val developmentCa = developmentCaPath.takeIf {it.isNotBlank()}?.let {rootProject.file(it)}
abstract class GeneratePawQuestDebugTrust : DefaultTask() {
    @get:Input abstract val projectHost: org.gradle.api.provider.Property<String>
    @get:InputFile @get:Optional @get:PathSensitive(PathSensitivity.NONE)
    abstract val developmentCertificate: org.gradle.api.file.RegularFileProperty
    @get:OutputDirectory abstract val outputDirectory: org.gradle.api.file.DirectoryProperty

    @TaskAction fun generate() {
        val directory=outputDirectory.get().asFile
        val raw=directory.resolve("raw/pawquest_development_ca.pem")
        val caFile=developmentCertificate.orNull?.asFile
        val host=projectHost.get()
        val projectTrust=if(caFile!=null) {
            require(host.isNotBlank() && host.matches(Regex("[a-zA-Z0-9.-]+"))) {"Development CA requires a valid Supabase host"}
            val certificate=caFile.inputStream().use {
                CertificateFactory.getInstance("X.509").generateCertificate(it) as X509Certificate
            }
            certificate.checkValidity()
            require(certificate.basicConstraints>=0) {"Development certificate must be a CA"}
            raw.parentFile.mkdirs();caFile.copyTo(raw,overwrite=true)
            """<domain-config cleartextTrafficPermitted="false"><domain includeSubdomains="false">$host</domain>
                <trust-anchors><certificates src="system"/><certificates src="@raw/pawquest_development_ca"/></trust-anchors></domain-config>"""
        } else {Files.deleteIfExists(raw.toPath());""}
        directory.resolve("xml").mkdirs()
        directory.resolve("xml/pawquest_debug_network_security.xml").writeText("""<?xml version="1.0" encoding="utf-8"?>
            <network-security-config><base-config cleartextTrafficPermitted="false"/>
            <domain-config cleartextTrafficPermitted="true"><domain includeSubdomains="false">10.0.2.2</domain>
            <domain includeSubdomains="false">127.0.0.1</domain><domain includeSubdomains="false">localhost</domain></domain-config>
            $projectTrust</network-security-config>""".trimIndent())
    }
}
val generateDebugTrust=tasks.register<GeneratePawQuestDebugTrust>("generatePawQuestDebugTrust") {
    projectHost.set(runCatching {URI(supabaseUrl).host}.getOrNull().orEmpty())
    developmentCa?.let {developmentCertificate.set(it)}
    outputDirectory.set(layout.buildDirectory.dir("generated/pawquestDebugTrust/res"))
}
androidComponents {
    onVariants(selector().withBuildType("debug")) { variant ->
        variant.sources.res?.addGeneratedSourceDirectory(generateDebugTrust,GeneratePawQuestDebugTrust::outputDirectory)
    }
}
// The Play upload artifact must be signed, versioned and configured. assembleRelease stays
// usable unsigned for local R8 checks; bundleRelease (what goes to Play) fails fast instead.
abstract class VerifyPawQuestRelease : DefaultTask() {
    @get:Input abstract val storeFile: org.gradle.api.provider.Property<String>
    @get:Input abstract val signingComplete: org.gradle.api.provider.Property<Boolean>
    @get:Input abstract val versionCode: org.gradle.api.provider.Property<String>
    @get:Input abstract val backendUrl: org.gradle.api.provider.Property<String>
    @get:Input abstract val backendKeyPresent: org.gradle.api.provider.Property<Boolean>
    @get:Input abstract val privacyUrl: org.gradle.api.provider.Property<String>
    @get:Input abstract val deletionUrl: org.gradle.api.provider.Property<String>
    @get:Input abstract val crashReporting: org.gradle.api.provider.Property<Boolean>

    @TaskAction fun verify() {
        val problems = buildList {
            if (storeFile.get().isBlank() || !signingComplete.get())
                add("PAWQUEST_RELEASE_STORE_FILE/_STORE_PASSWORD/_KEY_ALIAS/_KEY_PASSWORD must all be set")
            else if (!File(storeFile.get()).isFile) add("Release keystore not found")
            val code = versionCode.get().toIntOrNull()
            if (code == null || code <= 0) add("PAWQUEST_VERSION_CODE must be set to a positive integer")
            if (!backendUrl.get().startsWith("https://")) add("SUPABASE_URL must be an https:// project URL")
            if (!backendKeyPresent.get()) add("SUPABASE_PUBLISHABLE_KEY must be set")
            if (!privacyUrl.get().startsWith("https://")) add("PAWQUEST_PRIVACY_POLICY_URL must be an https:// URL")
            if (!deletionUrl.get().startsWith("https://")) add("PAWQUEST_ACCOUNT_DELETION_URL must be an https:// URL")
            if (!crashReporting.get()) add("androidApp/google-services.json is missing (Crashlytics is disclosed in the privacy policy)")
        }
        if (problems.isNotEmpty()) throw GradleException(
            "Release bundle is not publishable:\n - " + problems.joinToString("\n - "))
    }
}
val verifyRelease = tasks.register<VerifyPawQuestRelease>("verifyPawQuestRelease") {
    val store = publicSetting("PAWQUEST_RELEASE_STORE_FILE")
    storeFile.set(if (store.isBlank()) "" else rootProject.file(store).absolutePath)
    signingComplete.set(listOf("PAWQUEST_RELEASE_STORE_PASSWORD", "PAWQUEST_RELEASE_KEY_ALIAS",
        "PAWQUEST_RELEASE_KEY_PASSWORD").all { publicSetting(it).isNotBlank() })
    versionCode.set(publicSetting("PAWQUEST_VERSION_CODE"))
    backendUrl.set(supabaseUrl)
    backendKeyPresent.set(supabaseKey.isNotBlank())
    privacyUrl.set(privacyPolicyUrl)
    deletionUrl.set(accountDeletionUrl)
    crashReporting.set(firebaseConfigured)
}
tasks.matching { it.name == "bundleRelease" }.configureEach { dependsOn(verifyRelease) }

require(!supabaseKey.startsWith("sb_secret_")) { "Only a Supabase publishable/anon key belongs in the Android app." }
if (supabaseKey.isNotBlank() && !supabaseKey.startsWith("sb_publishable_")) {
    val role = runCatching {
        val payload = String(Base64.getUrlDecoder().decode(supabaseKey.split('.')[1]))
        Regex("\"role\"\\s*:\\s*\"([^\"]+)\"").find(payload)?.groupValues?.get(1)
    }.getOrNull()
    require(role == "anon") { "Only a Supabase publishable/anon key belongs in the Android app." }
}


kotlin {
    compilerOptions {
        jvmTarget = JvmTarget.JVM_11
    }
}
dependencies {
    coreLibraryDesugaring(libs.desugar.jdk.libs)
    implementation(project(":shared"))
    implementation(libs.androidx.work)
    implementation(libs.androidx.core.ktx)

    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtimeCompose)
    implementation(libs.koin.core)
    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.crashlytics)
    implementation(libs.androidx.credentials)
    implementation(libs.androidx.credentials.playServices)
    implementation(libs.googleid)
    implementation(libs.play.app.update)

    implementation(libs.compose.uiToolingPreview)
    debugImplementation(libs.compose.uiTooling)
}

android {
    namespace = "com.pawquest"
    compileSdk = libs.versions.android.compileSdk.get().toInt()

    defaultConfig {
        buildConfigField("String", "SUPABASE_URL", quoted(supabaseUrl))
        buildConfigField("String", "SUPABASE_PUBLISHABLE_KEY", quoted(supabaseKey))
        buildConfigField("String", "PRIVACY_POLICY_URL", quoted(privacyPolicyUrl))
        buildConfigField("String", "ACCOUNT_DELETION_URL", quoted(accountDeletionUrl))
        buildConfigField("boolean", "CRASHLYTICS_CONFIGURED", firebaseConfigured.toString())
        // OAuth *Web* client ID (public, not a secret). Blank hides "Continue with Google".
        buildConfigField("String", "GOOGLE_WEB_CLIENT_ID", quoted(publicSetting("PAWQUEST_GOOGLE_WEB_CLIENT_ID")))
        applicationId = "com.pawquest"
        minSdk = libs.versions.android.minSdk.get().toInt()
        targetSdk = libs.versions.android.targetSdk.get().toInt()
        versionCode = publicSetting("PAWQUEST_VERSION_CODE").ifBlank { "1" }.toInt()
        versionName = publicSetting("PAWQUEST_VERSION_NAME").ifBlank { "1.0.0" }
    }
    // Upload key comes from env/Gradle/local.properties only; keystores are git-ignored.
    val releaseStore = publicSetting("PAWQUEST_RELEASE_STORE_FILE")
    signingConfigs {
        if (releaseStore.isNotBlank()) create("release") {
            storeFile = rootProject.file(releaseStore)
            storePassword = publicSetting("PAWQUEST_RELEASE_STORE_PASSWORD")
            keyAlias = publicSetting("PAWQUEST_RELEASE_KEY_ALIAS")
            keyPassword = publicSetting("PAWQUEST_RELEASE_KEY_PASSWORD")
        }
    }
    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            signingConfigs.findByName("release")?.let { signingConfig = it }
            // R8 mapping upload (readable Crashlytics stack traces) only where explicitly enabled,
            // e.g. the CI release job; local and PR builds never contact Firebase.
            if (firebaseConfigured) (this as ExtensionAware).extensions
                .configure<com.google.firebase.crashlytics.buildtools.gradle.CrashlyticsExtension> {
                    mappingFileUploadEnabled = publicSetting("PAWQUEST_CRASHLYTICS_UPLOAD_MAPPING") == "true"
                }
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }
    compileOptions {
        isCoreLibraryDesugaringEnabled = true
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    // The app switches language in-app (Vietnamese/English), so every language must ship
    // in the base APK instead of Play's per-device language splits.
    bundle {
        language {
            enableSplit = false
        }
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
}
