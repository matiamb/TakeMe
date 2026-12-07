// Top-level build file where you can add configuration options common to all sub-projects/modules.
plugins {
    alias(libs.plugins.androidApplication) apply false
    alias(libs.plugins.jetbrainsKotlinAndroid) apply false
    alias(libs.plugins.kotlinCompose) apply false
    alias(libs.plugins.googleServices) apply false
    id("com.google.devtools.ksp") version "2.3.4" apply false
    alias(libs.plugins.hilt) apply false
}
buildscript {
    dependencies {
        classpath(libs.secrets.gradle.plugin)
    }
}