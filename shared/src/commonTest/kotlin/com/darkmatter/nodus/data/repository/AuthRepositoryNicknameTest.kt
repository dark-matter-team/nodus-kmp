package com.darkmatter.nodus.data.repository

import com.darkmatter.nodus.core.network.ApiResult
import com.darkmatter.nodus.testutil.AuthTestEnvironment
import com.darkmatter.nodus.testutil.FakeResponse
import com.darkmatter.nodus.testutil.authResponseJson
import com.darkmatter.nodus.testutil.badRequest
import com.darkmatter.nodus.testutil.errorJson
import com.darkmatter.nodus.testutil.ok
import com.darkmatter.nodus.testutil.userJson
import io.ktor.http.encodedPath
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull

class AuthRepositoryNicknameTest {

    @Test
    fun nothingIsSavedBeforeLogin() {
        val env = AuthTestEnvironment { FakeResponse(ok, "{}") }

        assertNull(env.repository.savedNickname())
    }

    @Test
    fun loginSavesNickname() = runBlocking {
        val env = AuthTestEnvironment { FakeResponse(ok, authResponseJson("token-1", nickname = "Ivanka")) }

        env.repository.login("ivanka@example.com", "secret123")

        assertEquals("Ivanka", env.repository.savedNickname())
    }

    @Test
    fun registerSavesNickname() = runBlocking {
        val env = AuthTestEnvironment { FakeResponse(ok, authResponseJson("token-1", nickname = "newbie")) }

        env.repository.register("new@example.com", "newbie", "secret123")

        assertEquals("newbie", env.repository.savedNickname())
    }

    @Test
    fun currentUserRequestUpdatesSavedNickname() = runBlocking {
        val env = AuthTestEnvironment { request ->
            if (request.url.encodedPath == "/api/users/me") FakeResponse(ok, userJson("fresh"))
            else FakeResponse(ok, "{}")
        }
        env.userStorage.saveNickname("old")

        val result = env.repository.getCurrentUser()

        assertIs<ApiResult.Success<*>>(result)
        assertEquals("fresh", env.repository.savedNickname())
    }

    @Test
    fun failedCurrentUserRequestKeepsSavedNickname() = runBlocking {
        val env = AuthTestEnvironment { FakeResponse(badRequest, errorJson("boom")) }
        env.userStorage.saveNickname("cached")

        val result = env.repository.getCurrentUser()

        assertIs<ApiResult.Error>(result)
        assertEquals("cached", env.repository.savedNickname())
    }

    @Test
    fun logoutForgetsNickname() = runBlocking {
        val env = AuthTestEnvironment { FakeResponse(ok, authResponseJson("token-1", nickname = "Ivanka")) }
        env.repository.login("ivanka@example.com", "secret123")

        env.repository.logout()

        assertNull(env.repository.savedNickname())
        assertEquals(false, env.sessionManager.isLoggedIn.value)
    }
}
