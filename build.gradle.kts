// Top-level build file where you can add configuration options common to all sub-projects/modules.
plugins {
    alias(libs.plugins.android.application) apply false
    // Upgrades the Kotlin Gradle plugin used by AGP's built-in Kotlin support.
    alias(libs.plugins.kotlin.android) apply false
}