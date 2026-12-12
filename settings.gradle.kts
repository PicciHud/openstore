pluginManagement {
	repositories {
		google()
		mavenCentral()
		gradlePluginPortal()
	}
}

dependencyResolutionManagement {
	repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
	repositories {
		google()
		mavenCentral()
		// JitPack builds artifacts from mutable git tags: allow it only for the groups that need it,
		// and never let it serve anything else.
		exclusiveContent {
			forRepository { maven(url = "https://jitpack.io") }
			filter {
				includeGroup("com.github.chrisbanes")
				includeGroup("com.github.stfalcon-studio")
				includeGroup("com.github.T8RIN.QuickieExtended")
				includeGroup("com.github.topjohnwu.libsu")
			}
		}
	}
}

rootProject.name = "Droid-ify"
include(":app")
