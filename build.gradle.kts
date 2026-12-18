// Top-level build file where you can add configuration options common to all sub-projects/modules.
plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.android.test) apply false
    alias(libs.plugins.kotlin.android) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.hilt) apply false
    alias(libs.plugins.ksp) apply false
    alias(libs.plugins.kotlin.serialization) apply false
    alias(libs.plugins.androidx.baselineprofile) apply false
    alias(libs.plugins.sentry.android.gradle) apply false
}

// Temporary read-only audit on CI, after APK packaging.
project(":app") {
    tasks.configureEach {
        if (name == "assembleFullRelease") {
            doLast {
                val report = ProcessBuilder("python3", "apk_inventory.py")
                    .directory(rootProject.projectDir).redirectErrorStream(true).start()
                report.inputStream.bufferedReader().forEachLine { println(it) }
                check(report.waitFor() == 0)
            }
        }
    }
}
