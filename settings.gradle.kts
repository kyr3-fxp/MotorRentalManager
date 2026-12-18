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

rootProject.name = "MotorRentalManager"

include(":app")
include(":core:common")
include(":core:designsystem")
include(":core:database")
include(":core:navigation")
include(":core:security")
include(":core:ui")
include(":domain")
include(":data")
include(":feature:dashboard")
include(":feature:motorcycles")
include(":feature:rentals")
include(":feature:history")
include(":feature:reports")
include(":feature:settings")
include(":testing")
