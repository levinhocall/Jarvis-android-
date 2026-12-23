package com.jarvis.assistant.data.preferences

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ChatDraftPersistenceTest {
    @Test
    fun encryptedDraftSurvivesPreferenceRecreation() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val preferences = AppPreferences(context)
        val original = preferences.chatDraft
        try {
            val draft = "Kal 7 बजे reminder ka draft\nDo not send yet"
            preferences.chatDraft = draft
            val reopened = AppPreferences(context)
            assertEquals(draft, reopened.chatDraft)
        } finally {
            preferences.chatDraft = original
        }
    }

    @Test
    fun clearingDraftRemovesPersistedValue() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val preferences = AppPreferences(context)
        val original = preferences.chatDraft
        try {
            preferences.chatDraft = "temporary"
            preferences.chatDraft = ""
            assertTrue(AppPreferences(context).chatDraft.isEmpty())
        } finally {
            preferences.chatDraft = original
        }
    }
}
