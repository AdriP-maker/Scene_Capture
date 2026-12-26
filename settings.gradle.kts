pluginManagement {
    repositories {
        google {
            content {
                includeGroupByRegex("com\\.android.*")
                includeGroupByRegex("com\\.google.*")
                includeGroupByRegex("androidx.*")
            }
        }
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "SceneCapture"

include(
    ":app",
    ":camera:hal",
    ":core:optics",
    ":core:exposure",
    ":core:astro",
    ":core:vision",
    ":core:catalog",
    ":core:thermal",
    ":core:data",
    ":render:gl",
)
