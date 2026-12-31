plugins {
    alias(libs.plugins.kotlin.jvm)
}

kotlin {
    jvmToolchain(17)
}

dependencies {
    // The archive rules live in core, and an extra that opens archives has to answer to the
    // same ones: the paths, the limits and the sink are the app's, not this folder's.
    implementation(project(":core:archive"))
    // Read-only RAR. The only library here under the UnRAR licence, which is why this folder
    // is the one the simple edition deletes.
    implementation(libs.junrar)
    testImplementation(libs.junit)
}
