pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    // Proje düzeyindeki depolar (ör. Kotlin/JS'in Node.js dağıtım deposu)
    // kullanılsın; hiç proje deposu tanımlanmadığında yukarıdaki depolar geçerli.
    repositoriesMode.set(RepositoriesMode.PREFER_PROJECT)
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "ots"

include(":composeApp")
