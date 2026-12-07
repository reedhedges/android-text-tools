package dev.androidtexttools.calendarevent.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import dev.androidtexttools.calendarevent.R

@Composable
fun MainScreen(
    state: MainUiState,
    modifier: Modifier = Modifier,
    onInputChanged: (String) -> Unit,
    onPasteFromClipboard: (String) -> Unit,
    onCreateEvent: () -> Unit,
    onNoDateDismiss: () -> Unit,
    onNoDateConfirm: () -> Unit,
    onNoDateCancelFromShare: () -> Unit,
) {
    val context = LocalContext.current
    val scroll = rememberScrollState()

    if (state.showNoDateDialog) {
        NoDateDialog(
            reason = state.lastNoDateReason,
            fromShare = state.entryFromShare,
            onDismiss = onNoDateDismiss,
            onConfirm = onNoDateConfirm,
            onCancelFromShare = onNoDateCancelFromShare,
        )
    }

    val colorScheme = MaterialTheme.colorScheme
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colorScheme.surfaceContainerHighest)
            .padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 420.dp)
                .fillMaxWidth()
                .verticalScroll(scroll),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            // painterResource supports VectorDrawable / raster only — not layer-list or adaptive mipmaps.
            // Keep a light plate behind the black glyph in both themes.
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color.White),
                contentAlignment = Alignment.Center,
            ) {
                Image(
                    painter = painterResource(R.drawable.ic_launcher_foreground),
                    contentDescription = stringResource(R.string.app_name),
                    modifier = Modifier.fillMaxSize(),
                )
            }
            Text(
                text = stringResource(R.string.main_title),
                style = MaterialTheme.typography.titleLarge,
                color = colorScheme.onBackground,
            )
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = colorScheme.surface,
                tonalElevation = 2.dp,
                shadowElevation = 4.dp,
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    OutlinedTextField(
                        value = state.inputText,
                        onValueChange = onInputChanged,
                        modifier = Modifier.fillMaxWidth(),
                        minLines = 8,
                        maxLines = 14,
                        enabled = !state.isParsing,
                    )
                    if (state.isParsing) {
                        CircularProgressIndicator()
                    }
                    Button(
                        onClick = {
                            readClipboardText(context)?.let(onPasteFromClipboard)
                                ?: onPasteFromClipboard("")
                        },
                        modifier = Modifier.fillMaxWidth(),
                        enabled = true,
                    ) {
                        Text(stringResource(R.string.paste_from_clipboard))
                    }
                    Button(
                        onClick = { onInputChanged("") },
                        modifier = Modifier.fillMaxWidth(),
                        enabled = !state.isParsing && state.inputText.isNotEmpty(),
                    ) {
                        Text(stringResource(R.string.clear_text))
                    }
                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                    Button(
                        onClick = onCreateEvent,
                        modifier = Modifier.fillMaxWidth(),
                        enabled = !state.isParsing && state.inputText.isNotBlank(),
                    ) {
                        Text(stringResource(R.string.create_event))
                    }
                }
            }
        }
    }
}

@Composable
private fun NoDateDialog(
    reason: String?,
    fromShare: Boolean,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
    onCancelFromShare: () -> Unit,
) {
    val message = reason?.let { stringResource(R.string.no_date_message_with_reason, it) }
        ?: stringResource(R.string.no_date_message)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.no_date_title)) },
        text = { Text(message) },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(stringResource(R.string.no_date_ok))
            }
        },
        dismissButton = {
            TextButton(
                onClick = {
                    if (fromShare) {
                        onCancelFromShare()
                    } else {
                        onDismiss()
                    }
                },
            ) {
                Text(stringResource(R.string.no_date_cancel))
            }
        },
    )
}

private fun readClipboardText(context: Context): String? {
    val manager = context.getSystemService(ClipboardManager::class.java) ?: return null
    val clip: ClipData = manager.primaryClip ?: return null
    if (clip.itemCount == 0) return null
    return clip.getItemAt(0).coerceToText(context)?.toString()?.takeIf { it.isNotBlank() }
}
