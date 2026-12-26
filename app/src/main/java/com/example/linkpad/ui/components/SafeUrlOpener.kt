package com.example.linkpad.ui.components

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import java.net.URI

/**
 * Classifies whether a URL should display a safety confirmation before launching externally.
 */
object SafeUrlGuard {
    fun needsWarning(url: String): Boolean {
        val trimmed = url.trim()
        if (trimmed.isEmpty()) return false
        return try {
            val scheme = URI(trimmed).scheme?.lowercase()
            scheme != "https"
        } catch (_: Exception) {
            !trimmed.startsWith("https://", ignoreCase = true)
        }
    }

    fun reasonText(url: String): String {
        val trimmed = url.trim()
        val scheme = runCatching { URI(trimmed).scheme?.lowercase() }.getOrNull()
        return when {
            scheme == "http" -> "This link uses unencrypted HTTP (not HTTPS). Your connection may be exposed on public networks."
            scheme.isNullOrBlank() -> "This link doesn't have a valid HTTPS scheme."
            else -> "This link uses an unusual scheme (\"$scheme:\") that could open another app or perform an unexpected action."
        }
    }
}

@Composable
fun UnsafeUrlWarningDialog(
    url: String,
    onConfirmOpen: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(24.dp),
        containerColor = MaterialTheme.colorScheme.surface,
        icon = {
            Icon(
                imageVector = Icons.Rounded.WarningAmber,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error
            )
        },
        title = { Text("Unencrypted or Unusual Link", fontWeight = FontWeight.Bold) },
        text = {
            Text(
                text = "${SafeUrlGuard.reasonText(url)}\n\n$url",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        },
        dismissButton = {
            OutlinedButton(onClick = onDismiss) {
                Text("Cancel")
            }
        },
        confirmButton = {
            Button(
                onClick = onConfirmOpen,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError
                )
            ) {
                Text("Open Anyway")
            }
        }
    )
}
