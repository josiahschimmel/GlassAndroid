package com.nuvio.tv.updater

import android.os.Build
import com.nuvio.tv.data.remote.dto.GitHubAssetDto

internal object AbiSelector {

    private val knownAbis = listOf(
        "arm64-v8a",
        "armeabi-v7a",
        "x86_64",
        "x86"
    )

    /**
     * Returns the APK this device can install, or null when there is none. A release gets its APKs one
     * by one after it is published, so one for another ABI may be the only asset for a moment. Waiting
     * is right then: that APK would download in full and fail to install.
     */
    fun chooseBestApkAsset(
        assets: List<GitHubAssetDto>,
        supportedAbis: List<String> = Build.SUPPORTED_ABIS?.toList().orEmpty()
    ): GitHubAssetDto? {
        val apkAssets = assets.filter { it.name.endsWith(".apk", ignoreCase = true) }

        // Prefer exact ABI match (in device preference order)
        for (abi in supportedAbis) {
            val candidate = apkAssets.firstOrNull { it.name.contains(abi, ignoreCase = true) }
            if (candidate != null) return candidate
        }

        // Fallback to a universal APK, or one that doesn't name an ABI.
        return apkAssets.firstOrNull { it.name.contains("universal", ignoreCase = true) }
            ?: apkAssets.firstOrNull { asset ->
                knownAbis.none { abi -> asset.name.contains(abi, ignoreCase = true) }
            }
    }
}
