package com.jarvis.assistant.ui.home

import org.junit.Assert.assertEquals
import org.junit.Test

class LiveErrorActionPolicyTest {
    @Test fun apiAndQuotaErrorsOpenApiSettings() {
        listOf("API_KEY_INVALID", "API_KEY_MISSING", "QUOTA_EXCEEDED").forEach {
            assertEquals(LiveErrorAction.API_SETTINGS, LiveErrorActionPolicy.actionFor(it))
        }
    }

    @Test fun protectedAndroidSettingsUseTheirOwnDestinations() {
        assertEquals(
            LiveErrorAction.ACCESSIBILITY_SETTINGS,
            LiveErrorActionPolicy.actionFor("ACCESSIBILITY_DISABLED")
        )
        assertEquals(
            LiveErrorAction.PERMISSIONS,
            LiveErrorActionPolicy.actionFor("PERMISSIONS_MISSING")
        )
    }

    @Test fun connectionAndRetryLimitErrorsUseExplicitRetry() {
        listOf("CONNECTION_ERROR", "RETRY_LIMIT_REACHED", "SETUP_REJECTED", null).forEach {
            assertEquals(LiveErrorAction.RETRY, LiveErrorActionPolicy.actionFor(it))
        }
    }
}
