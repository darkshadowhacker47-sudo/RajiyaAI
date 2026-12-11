package com.rajiya.ai.ui.components

import android.content.Context
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.rajiya.ai.R
import com.rajiya.ai.core.model.ConnectionStatus
import com.rajiya.ai.data.gemini.GeminiError
import com.rajiya.ai.ui.theme.AlertAmber
import com.rajiya.ai.ui.theme.ElectricBlue
import com.rajiya.ai.ui.theme.ErrorRed
import com.rajiya.ai.ui.theme.IceWhite
import com.rajiya.ai.ui.theme.MutedBlue
import com.rajiya.ai.ui.theme.NavySurface
import com.rajiya.ai.ui.theme.NeonCyan
import com.rajiya.ai.ui.theme.SignalGreen
import com.rajiya.ai.ui.theme.ThinkingViolet

fun ConnectionStatus.color(): Color = when (this) {
    ConnectionStatus.NOT_SET -> AlertAmber
    ConnectionStatus.SAVED -> NeonCyan
    ConnectionStatus.CHECKING -> ThinkingViolet
    ConnectionStatus.CONNECTED -> SignalGreen
    ConnectionStatus.REJECTED -> ErrorRed
    ConnectionStatus.OFFLINE -> AlertAmber
}

/** Human-readable text for an error. Never contains the API key. */
fun Context.errorText(error: GeminiError): String = when (error) {
    GeminiError.MissingKey -> getString(R.string.err_missing_key)
    GeminiError.InvalidKey -> getString(R.string.err_invalid_key)
    GeminiError.Quota -> getString(R.string.err_quota)
    GeminiError.ModelNotFound -> getString(R.string.err_model_not_found)
    is GeminiError.Server -> getString(R.string.err_server, error.code)
    GeminiError.NoInternet -> getString(R.string.err_no_internet)
    GeminiError.Timeout -> getString(R.string.err_timeout)
    is GeminiError.Blocked ->
        if (error.reason.isNullOrBlank()) getString(R.string.err_blocked_generic)
        else getString(R.string.err_blocked, error.reason)
    GeminiError.EmptyResponse -> getString(R.string.err_empty)
    is GeminiError.BadRequest ->
        if (error.detail.isNullOrBlank()) getString(R.string.err_bad_request_generic)
        else getString(R.string.err_bad_request, error.detail)
    is GeminiError.Unknown ->
        if (error.detail.isNullOrBlank()) getString(R.string.err_unknown_generic)
        else getString(R.string.err_unknown, error.detail)
    GeminiError.SecureStorageFailed -> getString(R.string.err_storage)
}

@Composable
fun rajiyaTextFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedTextColor = IceWhite,
    unfocusedTextColor = IceWhite,
    cursorColor = NeonCyan,
    focusedBorderColor = NeonCyan,
    unfocusedBorderColor = ElectricBlue.copy(alpha = 0.5f),
    focusedContainerColor = NavySurface,
    unfocusedContainerColor = NavySurface,
    focusedPlaceholderColor = MutedBlue,
    unfocusedPlaceholderColor = MutedBlue,
    focusedLabelColor = NeonCyan,
    unfocusedLabelColor = MutedBlue
)
