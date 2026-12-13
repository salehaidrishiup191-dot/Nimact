package com.example.browser

import java.util.UUID

data class BrowserTab(
    val id: String = UUID.randomUUID().toString(),
    val title: String = "New Tab",
    val url: String = SearchEngineHelper.HOMEPAGE_URL,
    val isPrivate: Boolean = false,
    val isPinned: Boolean = false,
    val isMuted: Boolean = false,
    val isDesktopMode: Boolean = false,
    val isReaderMode: Boolean = false,
    val groupId: String? = null,
    val zoomPercent: Int = 100,
    val progress: Int = 100,
    val isLoading: Boolean = false,
    val canGoBack: Boolean = false,
    val canGoForward: Boolean = false,
    val securityState: SecurityState = SecurityState.INTERNAL,
    val sslIssuer: String = "",
    val sslSubject: String = "",
    val sslValidUntil: String = ""
)

enum class SecurityState {
    INTERNAL,
    SECURE_HTTPS,
    INSECURE_HTTP,
    CERT_WARNING
}

data class FindInPageState(
    val isActive: Boolean = false,
    val query: String = "",
    val activeMatchIndex: Int = 0,
    val totalMatches: Int = 0
)

data class PendingSslWarning(
    val tabId: String,
    val url: String,
    val errorSummary: String
)

data class PendingPasswordSavePrompt(
    val domain: String,
    val originUrl: String,
    val username: String,
    val password: String
)

data class PendingSitePermissionPrompt(
    val origin: String,
    val permissionType: String, // "location", "camera_mic"
    val onGrant: () -> Unit,
    val onDeny: () -> Unit
)
