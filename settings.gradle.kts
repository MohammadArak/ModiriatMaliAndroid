pluginManagement {
    repositories {
        // Opt-in for environments where Google Maven is unreachable. Official repositories
        // remain the default. Never apply this mirror to Maven Central dependencies.
        val mirror = providers.gradleProperty("androidMavenMirror")
            .orElse(providers.environmentVariable("ANDROID_MAVEN_MIRROR")).orNull
        if (!mirror.isNullOrBlank()) {
            require(mirror == "https://maven.aliyun.com/repository/google") { "Unsupported Android Maven mirror" }
            maven(mirror) {
                content {
                    includeGroupByRegex("com\\.android.*")
                    includeGroupByRegex("androidx\\..*")
                    includeGroupByRegex("com\\.google\\.testing\\..*")
                }
            }
        }
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        val mirror = providers.gradleProperty("androidMavenMirror")
            .orElse(providers.environmentVariable("ANDROID_MAVEN_MIRROR")).orNull
        if (!mirror.isNullOrBlank()) {
            require(mirror == "https://maven.aliyun.com/repository/google") { "Unsupported Android Maven mirror" }
            maven(mirror) {
                content {
                    includeGroupByRegex("com\\.android.*")
                    includeGroupByRegex("androidx\\..*")
                    includeGroupByRegex("com\\.google\\.testing\\..*")
                }
            }
        }
        google()
        mavenCentral()
    }
}

rootProject.name = "ModiriatMali"
include(":app")
