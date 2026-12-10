plugins {
    id("com.android.application") version "9.4.1"
    id("org.jetbrains.kotlin.plugin.compose") version "2.4.21"
}
val run = providers.environmentVariable("GITHUB_RUN_NUMBER").orNull?.toLongOrNull()
val attempt = providers.environmentVariable("GITHUB_RUN_ATTEMPT").orNull?.toLongOrNull()
val ci = providers.environmentVariable("GITHUB_ACTIONS").orNull == "true"
val preview = providers.gradleProperty("nousPreview").orNull == "true"
val code = if (ci) {
    require(run != null && run in 1L..2_099_999L && attempt != null && attempt in 1L..999L)
    (requireNotNull(run) * 1000 + requireNotNull(attempt)).toInt()
} else 1
val signingPath = providers.environmentVariable("NOUS_SIGNING_KEYSTORE_PATH").orNull
val signingPassword = providers.environmentVariable("NOUS_SIGNING_STORE_PASSWORD").orNull
val signingAlias = providers.environmentVariable("NOUS_SIGNING_KEY_ALIAS").orNull
val signingKeyPassword = providers.environmentVariable("NOUS_SIGNING_KEY_PASSWORD").orNull
val signed = listOf(signingPath, signingPassword, signingAlias, signingKeyPassword).all { !it.isNullOrBlank() }
require(!ci || signed || preview) { "Unified signing required in CI" }
android {
    namespace = "com.nous.updates"
    compileSdk = 37
    defaultConfig {
        applicationId = "com.nous.updates"
        minSdk = 31
        targetSdk = 36
        versionCode = code
        manifestPlaceholders["updatesLabel"] = if (preview) "Updates Preview" else "Updates"
        versionName = if (preview) "1.0.0-preview.$run.$attempt" else if (ci) "1.0.0-ci.$run.$attempt" else "1.0.0-local"
    }
    if (preview) {
        buildTypes.getByName("debug").applicationIdSuffix = ".preview"
    }
    if (signed && !preview) {
        signingConfigs.create("nous") {
            storeFile = file(requireNotNull(signingPath))
            storeType = "PKCS12"
            storePassword = signingPassword
            keyAlias = signingAlias
            keyPassword = signingKeyPassword
        }
        buildTypes.getByName("debug").signingConfig = signingConfigs.getByName("nous")
        buildTypes.getByName("release").signingConfig = signingConfigs.getByName("nous")
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures { compose = true }
}
val pin = groovy.json.JsonSlurper().parse(rootProject.file("gradle/nous-design-system.lock.json")) as Map<*, *>
dependencies {
    implementation("com.felipeserver.nous:designsystem:"+pin["version"])
    implementation(platform("androidx.compose:compose-bom:2026.09.00"))
    implementation("androidx.compose.material3:material3:1.5.0")
    implementation("androidx.activity:activity-compose:1.13.0")
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.10.2")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    testImplementation("junit:junit:4.13.2")
}
