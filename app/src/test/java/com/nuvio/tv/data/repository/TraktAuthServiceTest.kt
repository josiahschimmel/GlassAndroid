package com.nuvio.tv.data.repository

import android.content.Context
import com.nuvio.tv.data.local.AuthSessionNoticeDataStore
import com.nuvio.tv.data.local.TraktAuthDataStore
import com.nuvio.tv.data.local.TraktAuthState
import com.nuvio.tv.data.remote.api.TraktApi
import com.nuvio.tv.data.remote.dto.trakt.TraktDeviceTokenRequestDto
import com.nuvio.tv.data.remote.dto.trakt.TraktRefreshTokenRequestDto
import com.nuvio.tv.data.remote.dto.trakt.TraktRevokeRequestDto
import com.squareup.moshi.Moshi
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import io.mockk.slot
import kotlinx.coroutines.test.runTest
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.Response

class TraktAuthServiceTest {

    // Test-only values passed straight to the service; BuildConfig is never touched.
    private val testClientId = "test-client-id"

    private val moshi = Moshi.Builder().build()

    @Test
    fun `refresh token 400 clears credentials and prevents another refresh`() = runTest {
        val traktApi = mockk<TraktApi>()
        val traktAuthDataStore = mockk<TraktAuthDataStore>()
        val authSessionNoticeDataStore = mockk<AuthSessionNoticeDataStore>()
        var authState = authenticatedState()

        coEvery { traktAuthDataStore.getCurrentState() } answers { authState }
        coEvery { traktAuthDataStore.clearAuth() } answers { authState = TraktAuthState() }
        coEvery { authSessionNoticeDataStore.markTraktReconnectRequired() } returns Unit
        coEvery { traktApi.refreshToken(any(), any()) } returns Response.error(400, "invalid_grant".toResponseBody())

        val service = newService(traktApi, traktAuthDataStore, authSessionNoticeDataStore)

        assertFalse(service.refreshTokenIfNeeded(force = true))
        assertFalse(service.refreshTokenIfNeeded(force = true))

        coVerify(exactly = 1) { traktApi.refreshToken(TraktApi.OAUTH_TOKEN_URL, any()) }
        coVerify(exactly = 1) { authSessionNoticeDataStore.markTraktReconnectRequired() }
        coVerify(exactly = 1) { traktAuthDataStore.clearAuth() }
    }

    @Test
    fun `client id alone is enough credentials`() {
        val service = newService(clientId = testClientId, clientSecret = "")
        assertTrue(service.hasRequiredCredentials())
    }

    @Test
    fun `blank client id is not enough credentials`() {
        val service = newService(clientId = "", clientSecret = "")
        assertFalse(service.hasRequiredCredentials())
    }

    @Test
    fun `refresh omits client_secret when blank and goes to auth host`() = runTest {
        val traktApi = mockk<TraktApi>()
        val traktAuthDataStore = mockk<TraktAuthDataStore>()
        val authSessionNoticeDataStore = mockk<AuthSessionNoticeDataStore>(relaxed = true)
        val url = slot<String>()
        val body = slot<TraktRefreshTokenRequestDto>()

        coEvery { traktAuthDataStore.getCurrentState() } returns authenticatedState()
        coEvery { traktAuthDataStore.clearAuth() } returns Unit
        coEvery { traktApi.refreshToken(capture(url), capture(body)) } returns
            Response.error(500, "".toResponseBody())

        val service = newService(traktApi, traktAuthDataStore, authSessionNoticeDataStore, clientSecret = "")
        service.refreshTokenIfNeeded(force = true)

        assertEquals("https://auth.trakt.tv/oauth/token", url.captured)
        assertEquals(null, body.captured.clientSecret)
        val json = moshi.adapter(TraktRefreshTokenRequestDto::class.java).toJson(body.captured)
        assertFalse("client_secret should be omitted: $json", json.contains("client_secret"))
        assertTrue("client_id should be present: $json", json.contains("\"client_id\":\"$testClientId\""))
        assertTrue("redirect_uri should be kept: $json", json.contains("\"redirect_uri\""))
    }

    @Test
    fun `refresh includes client_secret when configured`() = runTest {
        val traktApi = mockk<TraktApi>()
        val traktAuthDataStore = mockk<TraktAuthDataStore>()
        val body = slot<TraktRefreshTokenRequestDto>()

        coEvery { traktAuthDataStore.getCurrentState() } returns authenticatedState()
        coEvery { traktApi.refreshToken(any(), capture(body)) } returns
            Response.error(500, "".toResponseBody())

        val service = newService(
            traktApi,
            traktAuthDataStore,
            mockk(relaxed = true),
            clientSecret = "test-client-secret"
        )
        service.refreshTokenIfNeeded(force = true)

        val json = moshi.adapter(TraktRefreshTokenRequestDto::class.java).toJson(body.captured)
        assertTrue(json, json.contains("\"client_secret\":\"test-client-secret\""))
    }

    @Test
    fun `device token and revoke DTOs omit null client_secret`() {
        val deviceJson = moshi.adapter(TraktDeviceTokenRequestDto::class.java)
            .toJson(TraktDeviceTokenRequestDto(code = "device-code", clientId = testClientId))
        val revokeJson = moshi.adapter(TraktRevokeRequestDto::class.java)
            .toJson(TraktRevokeRequestDto(token = "access-token", clientId = testClientId))

        assertFalse(deviceJson, deviceJson.contains("client_secret"))
        assertFalse(revokeJson, revokeJson.contains("client_secret"))
    }

    private fun newService(
        traktApi: TraktApi = mockk(),
        traktAuthDataStore: TraktAuthDataStore = mockk(),
        authSessionNoticeDataStore: AuthSessionNoticeDataStore = mockk(relaxed = true),
        clientId: String = testClientId,
        clientSecret: String = ""
    ) = TraktAuthService(
        context = mockk<Context>(relaxed = true),
        traktApi = traktApi,
        traktAuthDataStore = traktAuthDataStore,
        authSessionNoticeDataStore = authSessionNoticeDataStore,
        clientId = clientId,
        clientSecret = clientSecret
    )

    private fun authenticatedState(): TraktAuthState {
        return TraktAuthState(
            accessToken = "access-token",
            refreshToken = "refresh-token",
            tokenType = "bearer",
            createdAt = 1L,
            expiresIn = 3600
        )
    }
}
