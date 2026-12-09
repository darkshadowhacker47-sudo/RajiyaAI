package com.rajiya.ai.core.model

import androidx.annotation.StringRes
import com.rajiya.ai.R

/** State of the link between the app and the Gemini API. */
enum class ConnectionStatus(@StringRes val labelRes: Int) {
    NOT_CONFIGURED(R.string.connection_not_configured),
    CHECKING(R.string.connection_checking),
    CONNECTED(R.string.connection_connected),
    ERROR(R.string.connection_error)
}
