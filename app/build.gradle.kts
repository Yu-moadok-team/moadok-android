import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

// FN-02 Google 로그인: 웹 OAuth 클라이언트 ID (서버 moadok.auth.google-client-id 와 같은 값)
// local.properties 에 moadok.googleWebClientId=xxxx.apps.googleusercontent.com 로 넣기 (git 에 안 올라감)
val localProps = Properties().apply {
    rootProject.file("local.properties").takeIf { it.exists() }?.inputStream()?.use { load(it) }
}
val googleWebClientId: String = localProps.getProperty("moadok.googleWebClientId")
    ?: providers.gradleProperty("MOADOK_GOOGLE_WEB_CLIENT_ID").orNull
    ?: ""

android {
    namespace = "com.moadok"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.moadok"
        minSdk = 26
        targetSdk = 36
        versionCode = 1
        versionName = "0.2.0-week2"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        buildConfigField("String", "GOOGLE_WEB_CLIENT_ID", "\"$googleWebClientId\"")
    }

    buildTypes {
        debug {
            applicationIdSuffix = ".dev"   // com.moadok → com.moadok.dev
        }
        release {
            optimization {
                enable = false
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    packaging {
        resources {
            excludes += "META-INF/DEPENDENCIES"
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
            excludes += "META-INF/LICENSE*"
            excludes += "META-INF/NOTICE*"
        }
    }
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.extended)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.security.crypto)
    testImplementation(libs.junit)
    // ViewModel 테스트 (Dispatchers.Main 대체, 가상 시간)
    testImplementation(libs.kotlinx.coroutines.test)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)
    implementation("com.google.android.gms:play-services-auth:21.2.0")
    implementation("com.google.api-client:google-api-client-android:2.2.0")
    implementation("com.google.apis:google-api-services-gmail:v1-rev20220404-2.0.0")
    implementation("androidx.work:work-runtime-ktx:2.9.1")
    implementation(libs.retrofit)
    implementation(libs.retrofit.gson)
    implementation(libs.okhttp)
    implementation(libs.okhttp.logging)
    // FN-02 Google 로그인 (Credential Manager + Sign in with Google)
    implementation(libs.androidx.credentials)
    implementation(libs.androidx.credentials.play.services)
    implementation(libs.googleid)
    // FN-20 프로필 사진, FN-23 서비스 아이콘 표시
    implementation(libs.coil.compose)
    implementation(libs.coil.network.okhttp)
    // FN-20 Android 8 사진 EXIF 회전 반영
    implementation(libs.androidx.exifinterface)
}
