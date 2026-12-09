package com.earread.app

import android.content.Context

object ContactFilter {
    // Initial behavior: allow all senders. A later settings screen can provide a selected-contacts list.
    fun allows(context: Context, sender: String): Boolean = true
}
