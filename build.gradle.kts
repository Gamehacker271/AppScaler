import org.gradle.api.GradleException
import org.gradle.api.tasks.Copy
import org.gradle.api.tasks.bundling.Zip
import java.io.File

// Top-level build file where you can add configuration options common to all sub-projects/modules.
plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.kotlin.android) apply false
    alias(libs.plugins.kotlin.compose) apply false
}

val distDir = layout.projectDirectory.dir("dist").asFile

fun resolveBuiltApk(): File {
    val overridePath = providers.gradleProperty("apkPath").orNull
    if (!overridePath.isNullOrBlank()) {
        val f = file(overridePath)
        if (!f.isFile) {
            throw GradleException("Specified -PapkPath does not exist: ${f.absolutePath}")
        }
        return f
    }

    val appOutputs = layout.projectDirectory.dir("app/build/outputs/apk").asFile
    val candidates = listOf(
        File(appOutputs, "release/app-release.apk"),
        File(appOutputs, "release/app-release-unsigned.apk"),
        File(appOutputs, "debug/app-debug.apk")
    )
    return candidates.firstOrNull { it.isFile }
        ?: throw GradleException(
            "No built APK found in ${appOutputs.absolutePath}. " +
                "Run ':app:assembleRelease' or ':app:assembleDebug' first, or pass -PapkPath=<path>."
        )
}

val packageAospTree by tasks.registering(Copy::class) {
    group = "packaging"
    description = "Assemble the AOSP / ROM source & prebuilt tree into dist/aosp-tree/"
    from(layout.projectDirectory.dir("packaging/aosp-tree"))
    into(File(distDir, "aosp-tree"))
    doLast {
        val apk = resolveBuiltApk()
        val destApk = File(distDir, "aosp-tree/AppScaler.apk")
        destApk.parentFile.mkdirs()
        apk.copyTo(destApk, overwrite = true)
    }
}

val packageKitchenSystemZip by tasks.registering(Zip::class) {
    group = "packaging"
    description = "Package Android Kitchen system/ priv-app ZIP into dist/AppScaler-kitchen-system.zip"
    destinationDirectory.set(distDir)
    archiveFileName.set("AppScaler-kitchen-system.zip")
    from(layout.projectDirectory.dir("packaging/kitchen/system")) {
        into("system")
    }
    from(provider { resolveBuiltApk() }) {
        into("system/priv-app/AppScaler")
        rename { "AppScaler.apk" }
    }
}

val packageKitchenProductZip by tasks.registering(Zip::class) {
    group = "packaging"
    description = "Package Android Kitchen product/ priv-app ZIP into dist/AppScaler-kitchen-product.zip"
    destinationDirectory.set(distDir)
    archiveFileName.set("AppScaler-kitchen-product.zip")
    from(layout.projectDirectory.dir("packaging/kitchen/product")) {
        into("product")
    }
    from(provider { resolveBuiltApk() }) {
        into("product/priv-app/AppScaler")
        rename { "AppScaler.apk" }
    }
}

val packageKitchenZips by tasks.registering {
    group = "packaging"
    description = "Package both Android Kitchen system/ and product/ ZIPs"
    dependsOn(packageKitchenSystemZip, packageKitchenProductZip)
}

val packageMagiskModule by tasks.registering(Zip::class) {
    group = "packaging"
    description = "Package flashable Magisk / KernelSU / APatch module into dist/AppScaler-magisk-ksu.zip"
    destinationDirectory.set(distDir)
    archiveFileName.set("AppScaler-magisk-ksu.zip")
    from(layout.projectDirectory.dir("packaging/magisk-module"))
    from(provider { resolveBuiltApk() }) {
        into("system/priv-app/AppScaler")
        rename { "AppScaler.apk" }
    }
}

val packageAll by tasks.registering {
    group = "packaging"
    description = "Build all distribution deliverables (AOSP tree, Kitchen system/product ZIPs, Magisk/KernelSU module ZIP)"
    dependsOn(packageAospTree, packageKitchenZips, packageMagiskModule)
}
