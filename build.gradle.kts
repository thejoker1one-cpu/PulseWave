plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.ksp) apply false
}

// OneDrive Desktop sync marks build/ folders as ReadOnly ReparsePoints, and non-ASCII paths
// can break JVM test workers on Windows. Redirect build outputs to ASCII temp storage when needed.
val projectPath = rootProject.projectDir.absolutePath
val needsExternalBuildDir = projectPath.contains("OneDrive", ignoreCase = true) ||
    projectPath.any { it.code > 127 }

if (needsExternalBuildDir) {
    val externalBuildRoot = file("${System.getProperty("java.io.tmpdir")}/IntelligentMusicPlayer-build")
    layout.buildDirectory.set(file("$externalBuildRoot/root"))
    subprojects {
        layout.buildDirectory.set(file("$externalBuildRoot/$name"))
    }
}
