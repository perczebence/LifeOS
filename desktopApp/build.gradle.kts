plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.compose.multiplatform)
    alias(libs.plugins.kotlin.compose)
}

dependencies {
    implementation(project(":core:common"))
    implementation(project(":core:ui"))
    implementation(project(":core:database"))

    implementation(project(":features:dashboard"))
    implementation(project(":features:home_tasks"))
    implementation(project(":features:weight_diet"))
    implementation(project(":features:routine"))
    implementation(project(":features:fasting"))

    implementation(compose.desktop.currentOs)
    implementation(compose.material3)
    implementation(compose.materialIconsExtended)
    implementation(libs.kotlinx.coroutines.swing)
    implementation(libs.sqlite.jdbc)
}

compose.desktop {
    application {
        mainClass = "com.lifeos.desktop.MainKt"
    }
}