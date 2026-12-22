package com.jarvis.assistant.automation.agent

import android.content.Context

/** A boolean journal survives process loss without making an old command executable. */
internal object RecoveryNotice {
    private const val OPEN = "in_progress"
    private const val REVIEW = "review_needed"
    private const val STORE = "task_recovery"
    private var attached = false

    @Synchronized
    fun attach(context: Context): Boolean {
        val prefs = context.applicationContext.getSharedPreferences(STORE, Context.MODE_PRIVATE)
        if (!attached) {
            if (prefs.getBoolean(OPEN, false)) {
                prefs.edit().putBoolean(REVIEW, true).remove(OPEN).apply()
            }
            AgentTaskEngine.attachCheckpoint { active ->
                prefs.edit().putBoolean(OPEN, active).apply()
            }
            attached = true
        }
        return prefs.getBoolean(REVIEW, false)
    }

    fun dismiss(context: Context) {
        context.getSharedPreferences(STORE, Context.MODE_PRIVATE).edit().remove(REVIEW).apply()
    }
}
