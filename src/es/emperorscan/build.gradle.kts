import io.github.keiyoushi.gradle.api.ContentWarning

plugins {
    alias(kei.plugins.extension)
}

keiyoushi {
    name = "Emperor Scan"
    theme = "imperiomanhwa"
    versionCode = 75
    contentWarning = ContentWarning.MIXED

    source {
        lang = "es"
        baseUrl = "https://imperiomanhwa.com"
    }
}
