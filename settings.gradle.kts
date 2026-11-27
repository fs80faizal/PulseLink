pluginManagement { repositories { google(); mavenCentral(); gradlePluginPortal() } }
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories { google(); mavenCentral() }
}
rootProject.name = "PulseLink"
include(":app", ":domain", ":data", ":core:designsystem", ":core:simulator", ":core:database", ":core:datastore", ":feature:dashboard", ":feature:devices", ":feature:history", ":feature:settings")
