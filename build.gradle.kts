import java.util.Base64

// Top-level build file where you can add configuration options common to all sub-projects/modules.
plugins {
  alias(libs.plugins.android.application) apply false
  alias(libs.plugins.kotlin.compose) apply false
  alias(libs.plugins.google.devtools.ksp) apply false
  alias(libs.plugins.secrets) apply false
  alias(libs.plugins.google.services) apply false
}

// Automatically provisions debug.keystore in external CI environments (such as GitHub Actions)
// while preserving AI Studio's required debugConfig and release signingConfigs intact.
val ensureCiDebugKeystore by tasks.registering {
  val isCi = providers.environmentVariable("CI").map { it.equals("true", ignoreCase = true) }.orElse(false)
  val isGithubActions = providers.environmentVariable("GITHUB_ACTIONS").map { it.equals("true", ignoreCase = true) }.orElse(false)
  val keystoreFile = layout.projectDirectory.file("debug.keystore").asFile
  val base64File = layout.projectDirectory.file("debug.keystore.base64").asFile

  onlyIf { (isCi.get() || isGithubActions.get()) && !keystoreFile.exists() }

  doLast {
    if (keystoreFile.exists()) return@doLast
    if (base64File.exists()) {
      val cleaned = base64File.readText().replace(Regex("\\s+"), "")
      keystoreFile.writeBytes(Base64.getDecoder().decode(cleaned))
    } else {
      val debugPass = System.getenv("ANDROID_DEBUG_KEYSTORE_PASSWORD") ?: "android"
      val process = ProcessBuilder(
        "keytool",
        "-genkeypair",
        "-keystore", keystoreFile.absolutePath,
        "-storepass", debugPass,
        "-alias", "androiddebugkey",
        "-keypass", debugPass,
        "-keyalg", "RSA",
        "-keysize", "2048",
        "-validity", "10000",
        "-dname", "CN=Android Debug,O=Android,C=US"
      ).inheritIO().start()
      val exitCode = process.waitFor()
      if (exitCode != 0) {
        throw GradleException("Failed to generate CI debug.keystore (keytool exit code $exitCode)")
      }
    }
  }
}

subprojects {
  tasks.matching {
    it.name == "validateSigningDebug" || it.name == "packageDebug" || it.name == "preDebugBuild"
  }.configureEach {
    dependsOn(rootProject.tasks.named("ensureCiDebugKeystore"))
  }
}
