import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

/** 供「相关信息」页展示发布时间（docs/03-规格契约.md UI-11）。 */
val buildTime: String = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"))

/**
 * 应用版本号。发新版时只需改这里：
 * 构建产物会命名为 `cdmanager-release-<版本号>.apk`，上传到云端 `cdmanager/apk-release/` 后
 * 客户端「检查更新」即可识别（docs/03-规格契约.md R42 / UC-13）。
 */
val appVersionName: String = "1.0.0"

/**
 * 签名配置。凭据保存在工程根目录的 keystore.properties（见 ADR-012）。
 * 该文件含明文密码，切勿提交到公共仓库。
 */
val keystorePropertiesFile = rootProject.file("keystore.properties")
val keystoreProperties = Properties().apply {
    if (keystorePropertiesFile.exists()) {
        keystorePropertiesFile.inputStream().use { load(it) }
    }
}

android {
    namespace = "com.billform.cdmanager"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.billform.cdmanager"
        minSdk = 26
        targetSdk = 35
        versionCode = 1
        versionName = appVersionName

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        vectorDrawables { useSupportLibrary = true }

        buildConfigField("String", "BUILD_TIME", "\"$buildTime\"")
    }

    signingConfigs {
        create("release") {
            if (keystorePropertiesFile.exists()) {
                storeFile = rootProject.file(keystoreProperties.getProperty("storeFile"))
                storePassword = keystoreProperties.getProperty("storePassword")
                keyAlias = keystoreProperties.getProperty("keyAlias")
                keyPassword = keystoreProperties.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
            signingConfig = signingConfigs.getByName("release")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    packaging {
        resources.excludes += "/META-INF/{AL2.0,LGPL2.1}"
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

// ---------------------------------------------------------------------------
// 成果物输出：把最新构建的 APK 复制到工程根目录 output/ 下。
// 文件名含版本号（R42），因此可被客户端「检查更新」识别：
//   output/cdmanager-debug-<版本号>.apk
//   output/cdmanager-release-<版本号>.apk
// 复制前清理同变体的旧产物，保证每个变体同时只存在一个 apk。
// ---------------------------------------------------------------------------
val outputDir = rootProject.layout.projectDirectory.dir("output")

/** 复制前清理该版本的旧产物，确保「每个版本只同时存在一个 apk」。 */
fun clearVariantApks(prefix: String) {
    val dir = outputDir.asFile
    if (dir.isDirectory) {
        dir.listFiles { file -> file.isFile && file.name.startsWith(prefix) && file.extension == "apk" }
            ?.forEach { it.delete() }
    }
}

tasks.register<Copy>("copyDebugApk") {
    group = "output"
    description = "构建 debug APK 并复制到 output/cdmanager-debug-<版本号>.apk"
    dependsOn("assembleDebug")
    doFirst { clearVariantApks("cdmanager-debug") }
    from(layout.buildDirectory.file("outputs/apk/debug/app-debug.apk"))
    into(outputDir)
    rename { "cdmanager-debug-$appVersionName.apk" }
}

tasks.register<Copy>("copyReleaseApk") {
    group = "output"
    description = "构建已签名 release APK 并复制到 output/cdmanager-release-<版本号>.apk"
    dependsOn("assembleRelease")
    doFirst { clearVariantApks("cdmanager-release") }
    from(layout.buildDirectory.file("outputs/apk/release/app-release.apk"))
    into(outputDir)
    rename { "cdmanager-release-$appVersionName.apk" }
}

/** 一键产出两个版本的成果物。 */
tasks.register("outputArtifacts") {
    group = "output"
    description = "产出 debug 与 release 两个版本的 APK 到 output/"
    dependsOn("copyDebugApk", "copyReleaseApk")
}

dependencies {
    implementation(project(":domain"))
    implementation(project(":data"))

    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("androidx.navigation:navigation-compose:2.8.5")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")

    implementation(platform("androidx.compose:compose-bom:2024.12.01"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")

    debugImplementation("androidx.compose.ui:ui-tooling")
    debugImplementation("androidx.compose.ui:ui-test-manifest")

    testImplementation("junit:junit:4.13.2")
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.9.0")

    androidTestImplementation(platform("androidx.compose:compose-bom:2024.12.01"))
    androidTestImplementation("androidx.compose.ui:ui-test-junit4")
    androidTestImplementation("androidx.test.ext:junit:1.2.1")
    androidTestImplementation("androidx.test.espresso:espresso-core:3.6.1")
}
