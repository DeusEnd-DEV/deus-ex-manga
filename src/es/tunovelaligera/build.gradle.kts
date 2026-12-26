import io.github.keiyoushi.gradle.api.ContentWarning

plugins {
    alias(kei.plugins.extension)
}

keiyoushi {
    name = "TuNovelaLigera"
    versionCode = 0
    contentWarning = ContentWarning.MIXED

    source {
        lang = "es"
        versionId = 1
        baseUrl = "https://tunovelaligera.com"
    }

    deeplink {
        path("/novelas/..*")
    }
}

dependencies {
    // -PbundleNovelSource makes a test build that loads in apps without NovelSource. Never publish it.
    if (providers.gradleProperty("bundleNovelSource").isPresent) {
        implementation(project(":lib:novelsource"))
    } else {
        compileOnly(project(":lib:novelsource"))
    }
    testImplementation(project(":lib:novelsource"))
}

// The @Source processor fails on the unit tests, which have no source of their own.
tasks.matching { it.name.startsWith("ksp") && it.name.endsWith("UnitTestKotlin") }.configureEach { enabled = false }
