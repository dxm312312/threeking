plugins {
    alias(libs.plugins.kotlin.jvm)
}

kotlin {
    jvmToolchain(17)
}

dependencies {
    implementation("com.badlogicgames.gdx:gdx:${libs.versions.gdx.get()}")
    implementation("com.badlogicgames.gdx:gdx-freetype:${libs.versions.gdx.get()}")
    implementation("org.json:json:20240303")
    testImplementation(libs.junit)
}

tasks.withType<Test> {
    workingDir = rootProject.projectDir
}
