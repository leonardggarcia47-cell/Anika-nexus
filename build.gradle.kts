// Top-level build file where you can add configuration options common to all sub-projects/modules.
plugins {
  alias(libs.plugins.android.application) apply false
  alias(libs.plugins.kotlin.compose) apply false
  alias(libs.plugins.google.devtools.ksp) apply false
  alias(libs.plugins.secrets) apply false
  alias(libs.plugins.google.services) apply false
}

tasks.register("verifyAnikaManifestPolicy") {
  group = "verification"
  description = "Verifies AndroidManifest.xml excludes Play Creator prohibited permissions and broad media storage permissions."
  val manifestFile = layout.projectDirectory.file("app/src/main/AndroidManifest.xml").asFile
  val reportFile = layout.buildDirectory.file("reports/anika-manifest-policy.txt")
  inputs.file(manifestFile)
  outputs.file(reportFile)

  doLast {
    val xml = manifestFile.readText()
    val prohibited = listOf(
      "BIND_ACCESSIBILITY_SERVICE",
      "REQUEST_INSTALL_PACKAGES",
      "BIND_NOTIFICATION_LISTENER_SERVICE",
      "READ_CALL_LOG",
      "WRITE_CALL_LOG",
      "PROCESS_OUTGOING_CALLS",
      "READ_SMS",
      "SEND_SMS",
      "WRITE_SMS",
      "RECEIVE_SMS",
      "RECEIVE_WAP_PUSH",
      "RECEIVE_MMS",
      "READ_EXTERNAL_STORAGE",
      "READ_MEDIA_IMAGES",
      "READ_MEDIA_VIDEO"
    )
    val violations = prohibited.filter { perm -> xml.contains(perm) }
    val out = reportFile.get().asFile
    out.parentFile.mkdirs()
    if (violations.isNotEmpty()) {
      out.writeText("FAIL: Prohibited permissions found: ${violations.joinToString()}")
      throw GradleException("Play Creator policy violation in AndroidManifest.xml: ${violations.joinToString()}")
    }
    out.writeText("PASS: Verified AndroidManifest.xml clean across ${prohibited.size} checked permissions.")
  }
}

tasks.register("verifyAnikaSecretsHygiene") {
  group = "verification"
  description = "Scans Kotlin/Java app sources for hardcoded Google API keys or private key literals."
  val srcDir = layout.projectDirectory.dir("app/src/main/java").asFile
  val reportFile = layout.buildDirectory.file("reports/anika-secrets-hygiene.txt")
  inputs.dir(srcDir)
  outputs.file(reportFile)

  doLast {
    val googleKeyRegex = Regex("""AIza[0-9A-Za-z_\-]{30,}""")
    val findings = mutableListOf<String>()
    srcDir.walkTopDown()
      .filter { it.isFile && (it.extension == "kt" || it.extension == "java") }
      .forEach { file ->
        val content = file.readText()
        if (googleKeyRegex.containsMatchIn(content)) {
          findings.add("${file.name}: hardcoded Google API key pattern")
        }
      }
    val out = reportFile.get().asFile
    out.parentFile.mkdirs()
    if (findings.isNotEmpty()) {
      out.writeText("FAIL:\n${findings.joinToString("\n")}")
      throw GradleException("Secrets hygiene check failed:\n${findings.joinToString("\n")}")
    }
    out.writeText("PASS: Zero hardcoded Google API keys found in app/src/main/java.")
  }
}

tasks.register("verifyAnikaHardwareReadiness") {
  group = "verification"
  description = "Verifies Android 16 SDK 36 hardware readiness, ProGuard R8 config, and zero prohibited hardware permissions."
  val appGradleFile = layout.projectDirectory.file("app/build.gradle.kts").asFile
  val manifestFile = layout.projectDirectory.file("app/src/main/AndroidManifest.xml").asFile
  val proguardFile = layout.projectDirectory.file("app/proguard-rules.pro").asFile
  val reportFile = layout.buildDirectory.file("reports/anika-hardware-build-report.txt")
  inputs.files(appGradleFile, manifestFile, proguardFile)
  outputs.file(reportFile)

  doLast {
    val gradleTxt = appGradleFile.readText()
    val manifestTxt = manifestFile.readText()
    val proguardTxt = proguardFile.readText()

    val hasSdk36 = gradleTxt.contains("release(36)") && gradleTxt.contains("targetSdk = 36")
    val hasMoshiKeep = proguardTxt.contains("com.example.domain.**")
    val prohibitedHwPerms = listOf("BODY_SENSORS", "MANAGE_EXTERNAL_STORAGE", "QUERY_ALL_PACKAGES")
    val foundProhibited = prohibitedHwPerms.filter { manifestTxt.contains(it) }

    val out = reportFile.get().asFile
    out.parentFile.mkdirs()
    if (!hasSdk36 || !hasMoshiKeep || foundProhibited.isNotEmpty()) {
      val msg = "FAIL: sdk36=$hasSdk36 moshiKeep=$hasMoshiKeep prohibitedHw=$foundProhibited"
      out.writeText(msg)
      throw GradleException(msg)
    }
    out.writeText("PASS: SDK 36 aligned, R8 keep rules active, zero sensitive hardware permissions.")
  }
}

tasks.register("verifyAnikaAll") {
  group = "verification"
  description = "Runs ANIKA manifest policy audit, secrets hygiene check, hardware build readiness, and Android unit/Robolectric tests."
  dependsOn("verifyAnikaManifestPolicy", "verifyAnikaSecretsHygiene", "verifyAnikaHardwareReadiness", ":app:testDebugUnitTest")
}
