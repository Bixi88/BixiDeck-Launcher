buildscript {
    repositories {
        google()
        mavenCentral()
    }
    dependencies {
        // AGP 9 include Kotlin 2.2.10; qui lo alziamo per allinearlo al compilatore Compose.
        classpath("org.jetbrains.kotlin:kotlin-gradle-plugin:2.4.10")
    }
}

plugins {
    id("com.android.application") version "9.1.1" apply false
    id("org.jetbrains.kotlin.plugin.compose") version "2.4.10" apply false
}
