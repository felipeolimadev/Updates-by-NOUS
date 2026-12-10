pluginManagement {
    repositories {
        gradlePluginPortal()
        google()
        mavenCentral()
    }
    resolutionStrategy {
        eachPlugin {
            if (requested.id.namespace == "androidx") {
                useModule("androidx.compose:compose-bom:2024.10.00")
            }
        }
    }
}

val preview = providers.gradleProperty("nousPreview").orNull == "true"
if (preview) {
    val source = file(".preview/design-system")
    val pin = groovy.json.JsonSlurper().parse(file("gradle/nous-design-system.lock.json")) as Map<*, *>
    check(source.isDirectory) { "Preview requires the exact public NOUS Design System source checkout" }
    val sha = providers.exec { workingDir(source); commandLine("git", "rev-parse", "HEAD") }.standardOutput.asText.get().trim()
    check(sha == pin["source_sha"]) { "Preview Design System source does not match lock" }
    check(providers.exec { workingDir(source); commandLine("git", "status", "--porcelain") }.standardOutput.asText.get().isBlank()) { "Preview Design System source must be clean" }
    includeBuild(source) {
        dependencySubstitution {
            substitute(module("com.felipeserver.nous:designsystem")).using(project(":designsystem"))
        }
    }
} else {
    // Fail closed before any dependency resolution; no stale cache or local shared library.
    val syncPython = providers.environmentVariable("NOUS_PYTHON").orElse(
        if (System.getProperty("os.name").startsWith("Windows", ignoreCase = true)) "python" else "python3"
    )
    val verification = providers.exec {
        workingDir(rootDir)
        commandLine(syncPython.get(), "tools/sync_design_system.py", "--verify-pinned")
        isIgnoreExitValue = true
    }
    check(verification.result.get().exitValue == 0) {
        "NOUS Design System pre-build verification failed: " + verification.standardError.asText.get().trim()
    }

}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
        exclusiveContent {
            forRepository {
                maven {
                    url = uri("https://maven.pkg.github.com/felipeolimadev/Design-System-NOUS")
                    credentials {
                        username = providers.environmentVariable("NOUS_PACKAGES_USER").orElse(providers.gradleProperty("gpr.user")).orElse(providers.environmentVariable("GITHUB_ACTOR")).orNull
                        password = providers.environmentVariable("NOUS_PACKAGES_TOKEN").orElse(providers.gradleProperty("gpr.key")).orElse(providers.environmentVariable("GITHUB_TOKEN")).orNull
                    }
                }
            }
            filter { includeGroup("com.felipeserver.nous") }
        }
    }
}


rootProject.name = "Updates-by-NOUS"
include(":app")
