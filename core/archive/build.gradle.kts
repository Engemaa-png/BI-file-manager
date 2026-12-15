plugins {
    alias(libs.plugins.kotlin.jvm)
}

kotlin {
    jvmToolchain(17)
}

dependencies {
    api(project(":core:model"))
    implementation(libs.commons.compress)
    implementation(libs.zip4j)
    implementation(libs.xz)
    testImplementation(libs.junit)
}
