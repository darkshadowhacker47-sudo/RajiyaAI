package com.rajiya.ai.core.model

import androidx.annotation.StringRes
import com.rajiya.ai.R

/** State of the Gemini API key / connection, shown as a status pill. */
enum class ConnectionStatus(@StringRes val labelRes: Int) {
    NOT_SET(R.string.status_not_set),
    SAVED(R.string.status_saved),
    CHECKING(R.string.status_checking),
    CONNECTED(R.string.status_connected),
    REJECTED(R.string.status_rejected),
    OFFLINE(R.string.status_offline)
}
