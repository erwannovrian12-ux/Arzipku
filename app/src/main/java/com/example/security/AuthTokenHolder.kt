package com.example.security

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Holds the short-lived Google OAuth 2.0 access token strictly in memory.
 * Never persisted to disk, SharedPreferences, or logs.
 */
@Singleton
class AuthTokenHolder @Inject constructor() {
    private val _accessToken = MutableStateFlow<String?>(null)
    val accessToken: StateFlow<String?> = _accessToken.asStateFlow()

    fun setToken(token: String?) {
        _accessToken.value = token
    }

    fun getTokenOrNull(): String? = _accessToken.value

    fun clear() {
        _accessToken.value = null
    }
}
