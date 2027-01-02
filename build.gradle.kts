import org.jetbrains.intellij.platform.gradle.IntelliJPlatformType
import org.jetbrains.intellij.platform.gradle.TestFrameworkType
import org.jetbrains.intellij.platform.gradle.tasks.PatchPluginXmlTask
import org.jetbrains.intellij.platform.gradle.tasks.PrepareSandboxTask
import org.jetbrains.intellij.platform.gradle.tasks.VerifyPluginTask
import java.net.URI
import java.security.MessageDigest
import org.jetbrains.kotlin.gradle.dsl.KotlinVersion
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.tasks.KotlinCompile

// Security alignment of build-only dependencies; plugin runtime libraries are unchanged.
buildscript {
    dependencies {
        classpath(platform("com.fasterxml.jackson:jackson-bom:2.23.1"))
        classpath("org.jsoup:jsoup:1.24.1")
    }
}

plugins {
    id("java")
    id("org.jetbrains.intellij.platform") version "2.20.1"
    id("org.jetbrains.kotlin.jvm") version "2.4.20"
}

group = "net.gmmhub"
val pluginVersion = project.findProperty("pluginVersion")?.toString() ?: "0.10.7"
val marketplaceChannel = project.findProperty("pluginChannel")?.toString() ?: "default"
val stableVersionPattern = Regex("^(0|[1-9][0-9]*)\\.(0|[1-9][0-9]*)\\.(0|[1-9][0-9]*)$")
val eapVersionPattern = Regex("^(0|[1-9][0-9]*)\\.(0|[1-9][0-9]*)\\.(0|[1-9][0-9]*)-eap\\.([1-9][0-9]*)$")

when (marketplaceChannel) {
    "default" -> require(stableVersionPattern.matches(pluginVersion)) {
        "The default Marketplace channel requires a stable X.Y.Z version. Got: $pluginVersion"
    }
    "eap" -> require(eapVersionPattern.matches(pluginVersion)) {
        "The eap Marketplace channel requires an X.Y.Z-eap.N version with N >= 1. Got: $pluginVersion"
    }
    else -> error("Unsupported Marketplace channel: $marketplaceChannel")
}

version = pluginVersion

repositories {
    mavenCentral()
    intellijPlatform {
        defaultRepositories()
    }
}

dependencies {
    intellijPlatform {
        intellijIdea("2026.1.4")
        bundledPlugin("org.jetbrains.plugins.textmate")
        testFramework(TestFrameworkType.Platform)
    }

    testImplementation("junit:junit:4.13.2")
}

java {
    toolchain {
        languageVersion.set(JavaLanguageVersion.of(21))
    }
}

// The language server and grammar come from a released gmm-haproxy-vscode VSIX (Open VSX),
// pinned by version and SHA-256 in gradle.properties. See README "Bundled language server" to bump it.
val haproxyServerVersion = providers.gradleProperty("haproxyServerVersion").get()
val haproxyServerSha256 = providers.gradleProperty("haproxyServerSha256").get()
val haproxyServerVsix = layout.buildDirectory.file("haproxy-server/gmm-haproxy-vscode-$haproxyServerVersion.vsix")
val haproxyServerDir = layout.buildDirectory.dir("haproxy-server/extension")

val downloadLanguageServer = tasks.register("downloadLanguageServer") {
    group = "build"
    description = "Downloads the pinned gmm-haproxy-vscode VSIX and checks its SHA-256."
    val version = haproxyServerVersion
    val expectedSha256 = haproxyServerSha256
    val vsix = haproxyServerVsix
    inputs.property("version", version)
    inputs.property("sha256", expectedSha256)
    outputs.file(vsix)

    doLast {
        val target = vsix.get().asFile
        val url = "https://open-vsx.org/api/gmm/gmm-haproxy-vscode/$version/file/gmm.gmm-haproxy-vscode-$version.vsix"
        target.parentFile.mkdirs()
        URI(url).toURL().openStream().use { input -> target.outputStream().use { input.copyTo(it) } }
        val actual = MessageDigest.getInstance("SHA-256").digest(target.readBytes()).joinToString("") { "%02x".format(it) }
        if (actual != expectedSha256) {
            target.delete()
            throw GradleException("SHA-256 mismatch for $url: expected $expectedSha256, got $actual")
        }
    }
}

val extractLanguageServer = tasks.register<Sync>("extractLanguageServer") {
    group = "build"
    description = "Extracts server.js, the TextMate grammar and the language configuration from the pinned VSIX."
    from(zipTree(downloadLanguageServer.map { haproxyServerVsix.get() })) {
        include(
            "extension/server/out/server.js",
            "extension/syntaxes/haproxy.tmLanguage.json",
            "extension/language-configuration.json",
        )
        eachFile { path = path.removePrefix("extension/") }
        includeEmptyDirs = false
    }
    into(haproxyServerDir)
}

val fetchHaproxyCorpus = tasks.register<Exec>("fetchHaproxyCorpus") {
    group = "verification"
    description = "Fetches 50-200 pinned public HAProxy and Kubernetes corpus files plus the HAProxy 3.2 reg-tests."
    inputs.file(layout.projectDirectory.file("test/corpus/sources.json"))
    inputs.file(layout.projectDirectory.file("scripts/fetch-haproxy-corpus.cjs"))
    outputs.file(layout.projectDirectory.file(".cache/haproxy-corpus/index.json"))
    commandLine("node", layout.projectDirectory.file("scripts/fetch-haproxy-corpus.cjs").asFile.absolutePath)
}

val corpusTest = tasks.register<Exec>("corpusTest") {
    group = "verification"
    description = "Runs the bundled language server over the pinned real-world corpus."
    dependsOn(extractLanguageServer, fetchHaproxyCorpus)
    inputs.file(layout.projectDirectory.file("scripts/test-haproxy-corpus.cjs"))
    inputs.dir(layout.projectDirectory.dir("examples"))
    inputs.file(layout.projectDirectory.file(".cache/haproxy-corpus/index.json"))
    inputs.file(haproxyServerDir.map { it.file("server/out/server.js") })
    commandLine("node", layout.projectDirectory.file("scripts/test-haproxy-corpus.cjs").asFile.absolutePath)
}

val docsCheck = tasks.register<Exec>("docsCheck") {
    group = "verification"
    description = "Checks that generated README documentation is current."
    inputs.file(layout.projectDirectory.file("README.md"))
    inputs.file(layout.projectDirectory.file("src/main/kotlin/net/gmmhub/haproxy/HaproxySettings.kt"))
    inputs.file(layout.projectDirectory.file("scripts/generate-readme-settings.cjs"))
    commandLine("node", layout.projectDirectory.file("scripts/generate-readme-settings.cjs").asFile.absolutePath, "--check")
}

val marketplaceLinksTest = tasks.register<Exec>("marketplaceLinksTest") {
    group = "verification"
    description = "Tests the decoded Marketplace href validation."
    inputs.files(
        layout.projectDirectory.file("scripts/release/validate-marketplace-links.cjs"),
        layout.projectDirectory.file("scripts/release/validate-marketplace-links.test.cjs"),
    )
    commandLine(
        "node",
        "--test",
        layout.projectDirectory.file("scripts/release/validate-marketplace-links.test.cjs").asFile.absolutePath,
    )
}

val marketplaceLinksCheck = tasks.register<Exec>("marketplaceLinksCheck") {
    group = "verification"
    description = "Rejects grave accents in decoded UTM values in the generated Marketplace metadata."
    val patchPluginXml = tasks.named<PatchPluginXmlTask>("patchPluginXml")
    val generatedPluginXml = patchPluginXml.flatMap { it.outputFile }
    dependsOn(patchPluginXml, marketplaceLinksTest)
    inputs.file(generatedPluginXml)
    inputs.file(layout.projectDirectory.file("scripts/release/validate-marketplace-links.cjs"))
    commandLine(
        "node",
        layout.projectDirectory.file("scripts/release/validate-marketplace-links.cjs").asFile.absolutePath,
        generatedPluginXml.get().asFile.absolutePath,
    )
}

tasks {
    check {
        dependsOn(corpusTest, docsCheck, marketplaceLinksCheck)
    }

    named("publishPlugin") {
        dependsOn(marketplaceLinksCheck)
    }

    withType<JavaCompile>().configureEach {
        sourceCompatibility = "21"
        targetCompatibility = "21"
    }

    withType<KotlinCompile>().configureEach {
        compilerOptions {
            jvmTarget.set(JvmTarget.JVM_21)
            apiVersion.set(KotlinVersion.KOTLIN_2_3)
            languageVersion.set(KotlinVersion.KOTLIN_2_3)
        }
    }

    withType<PrepareSandboxTask>().configureEach {
        dependsOn(extractLanguageServer)
        val pluginDir = intellijPlatform.projectName.get()
        from(haproxyServerDir.map { it.file("server/out/server.js") }) {
            into("$pluginDir/language-server")
        }
        from(haproxyServerDir.map { it.file("syntaxes/haproxy.tmLanguage.json") }) {
            into("$pluginDir/textmate/haproxy/syntaxes")
        }
        from(haproxyServerDir.map { it.file("language-configuration.json") }) {
            into("$pluginDir/textmate/haproxy")
        }
        from(layout.projectDirectory.file("src/main/textmate/package.json")) {
            into("$pluginDir/textmate/haproxy")
        }
    }

    // The verifier's default ~/.pluginVerifier extraction directory is unsafe when repositories run it concurrently.
    withType<VerifyPluginTask>().configureEach {
        jvmArgs("-Dplugin.verifier.home.dir=${layout.buildDirectory.dir("plugin-verifier-home").get().asFile.absolutePath}")
    }

    runIde {
        argumentProviders += CommandLineArgumentProvider {
            listOf(layout.projectDirectory.dir("demo").asFile.absolutePath)
        }
        jvmArgumentProviders += CommandLineArgumentProvider {
            listOf(
                "-Didea.trust.all.projects=true",
                "-Djb.consents.confirmation.enabled=false",
                "-Djb.privacy.policy.text=<!--999.999-->",
                "-Dide.show.tips.on.startup.default.value=false",
            )
        }
    }
}

intellijPlatform {
    buildSearchableOptions = false

    pluginConfiguration {
        ideaVersion {
            sinceBuild = "261.26222"
            untilBuild = provider { null }
        }
    }

    pluginVerification {
        ides {
            // -PverifierLocalIdes=/path/a,/path/b reuses already extracted IDEs (saves several GB per IDE).
            val localIdes = providers.gradleProperty("verifierLocalIdes").orNull
            if (localIdes != null) {
                localIdes.split(",").forEach { local(file(it.trim())) }
            } else {
                create(IntelliJPlatformType.IntellijIdea, "2026.1.4")
                create(IntelliJPlatformType.IntellijIdea, "2026.2.3")
                create(IntelliJPlatformType.IntellijIdea, "2026.3")
                // Latest stable (2026.3.1) as of 2026-12-13; keep an explicit build for reproducible verification.
                create(IntelliJPlatformType.IntellijIdea, "263.8311.190")
                create(IntelliJPlatformType.PyCharm, "2026.3.1")
            }
        }
    }

    signing {
        certificateChain = System.getenv("CERTIFICATE_CHAIN")
        privateKey = System.getenv("PRIVATE_KEY")
        password = System.getenv("PRIVATE_KEY_PASSWORD")
    }

    publishing {
        token = System.getenv("PUBLISH_TOKEN")
        channels = listOf(marketplaceChannel)
    }
}

intellijPlatformTesting.runIde.register("runPyCharm") {
    type = IntelliJPlatformType.PyCharm
    version = "2026.1.4"
    task {
        argumentProviders += CommandLineArgumentProvider {
            listOf(layout.projectDirectory.dir("demo").asFile.absolutePath)
        }
        jvmArgumentProviders += CommandLineArgumentProvider {
            listOf(
                "-Didea.trust.all.projects=true",
                "-Djb.consents.confirmation.enabled=false",
                "-Djb.privacy.policy.text=<!--999.999-->",
            )
        }
    }
}
