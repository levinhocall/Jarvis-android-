package com.jarvis.assistant.data.repository

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.jarvis.assistant.data.preferences.AppPreferences
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ChatHistoryDeletePersistenceTest {
    @Test
    fun selectedTurnDeletionPersistsWithoutClearingOtherTurns() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val preferences = AppPreferences(context)
        val original = preferences.loadChatHistory()
        try {
            preferences.clearChatHistory()
            val repository = ChatRepository(preferences)
            repository.addTurn("पहला सवाल", "first answer")
            repository.addTurn("second question", "दूसरा जवाब")
            val before = repository.turns.value
            assertEquals(2, before.size)

            assertTrue(repository.deleteTurn(before.first().id))
            assertFalse(repository.deleteTurn("missing"))
            val reopened = ChatRepository(preferences)
            assertEquals(1, reopened.turns.value.size)
            assertEquals("second question", reopened.turns.value.single().userTranscript)
        } finally {
            preferences.saveChatHistory(original)
        }
    }
}
