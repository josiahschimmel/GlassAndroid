package com.nuvio.tv.updater

import com.nuvio.tv.BuildConfig
import com.nuvio.tv.core.build.AppFeaturePolicy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GlassUpdateSourceTest {
    @Test
    fun updatesComeOnlyFromGlassRepository() {
        assertEquals("josiahschimmel", BuildConfig.GITHUB_OWNER)
        assertEquals("GlassAndroid", BuildConfig.GITHUB_REPO)
    }

    @Test
    fun updaterIsEnabledForFullBuilds() {
        assertTrue(AppFeaturePolicy.inAppUpdatesEnabled)
    }

    @Test
    fun installedVersionIsComparableWithReleaseTags() {
        // An unparseable local version (e.g. "0.6") makes isRemoteNewer always false,
        // which would silently disable updates.
        assertNotNull(VersionUtils.parse(BuildConfig.VERSION_NAME))
        assertTrue(VersionUtils.isRemoteNewer("v99.0.0", BuildConfig.VERSION_NAME))
    }
}
