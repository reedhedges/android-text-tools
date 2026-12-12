package dev.androidtexttools.calendarevent.ui

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.res.painterResource
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import dev.androidtexttools.calendarevent.BuildConfig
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

    var showFeedbackIncludeTextDialog by remember { mutableStateOf(false) }
    var awaitingFeedbackReturn by remember { mutableStateOf(false) }
    var showFeedbackThankYouDialog by remember { mutableStateOf(false) }
    val awaitingFeedbackReturnRef = rememberUpdatedState(awaitingFeedbackReturn)
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME && awaitingFeedbackReturnRef.value) {
                awaitingFeedbackReturn = false
                showFeedbackThankYouDialog = true
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    val colorScheme = MaterialTheme.colorScheme
    val feedbackEmail = stringResource(R.string.feedback_email)
    val feedbackSubject = stringResource(R.string.feedback_email_subject, BuildConfig.GIT_SHORT_COMMIT)
    val feedbackBodyPrompt = stringResource(R.string.feedback_email_body_prompt)
    val noEmailAppMessage = stringResource(R.string.error_no_email_app)

    if (showFeedbackIncludeTextDialog) {
        FeedbackIncludeTextDialog(
            onInclude = {
                showFeedbackIncludeTextDialog = false
                if (
                    openFeedbackEmail(
                        context = context,
                        email = feedbackEmail,
                        subject = feedbackSubject,
                        feedbackPrompt = feedbackBodyPrompt,
                        appText = state.inputText,
                        missingAppMessage = noEmailAppMessage,
                    )
                ) {
                    awaitingFeedbackReturn = true
                }
            },
            onOmit = {
                showFeedbackIncludeTextDialog = false
                if (
                    openFeedbackEmail(
                        context = context,
                        email = feedbackEmail,
                        subject = feedbackSubject,
                        feedbackPrompt = feedbackBodyPrompt,
                        appText = null,
                        missingAppMessage = noEmailAppMessage,
                    )
                ) {
                    awaitingFeedbackReturn = true
                }
            },
            onDismiss = { showFeedbackIncludeTextDialog = false },
        )
    }

    if (showFeedbackThankYouDialog) {
        FeedbackThankYouDialog(onDismiss = { showFeedbackThankYouDialog = false })
    }
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colorScheme.surfaceContainerHighest)
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .widthIn(max = 420.dp)
                .fillMaxWidth()
                .verticalScroll(scroll),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(20.dp, Alignment.CenterVertically),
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
        TextButton(
            onClick = { showFeedbackIncludeTextDialog = true },
        ) {
            Text(
                text = stringResource(R.string.send_feedback),
                style = MaterialTheme.typography.bodyMedium,
                color = colorScheme.primary,
                textDecoration = TextDecoration.Underline,
            )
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

@Composable
private fun FeedbackThankYouDialog(onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.feedback_thank_you_title)) },
        text = { Text(stringResource(R.string.feedback_thank_you_message)) },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.no_date_ok))
            }
        },
    )
}

@Composable
private fun FeedbackIncludeTextDialog(
    onInclude: () -> Unit,
    onOmit: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.feedback_include_text_title)) },
        text = { Text(stringResource(R.string.feedback_include_text_message)) },
        confirmButton = {
            TextButton(onClick = onInclude) {
                Text(stringResource(R.string.feedback_include_text_yes))
            }
        },
        dismissButton = {
            TextButton(onClick = onOmit) {
                Text(stringResource(R.string.feedback_include_text_no))
            }
        },
    )
}

private fun openFeedbackEmail(
    context: Context,
    email: String,
    subject: String,
    feedbackPrompt: String,
    appText: String?,
    missingAppMessage: String,
): Boolean {
    val intent = FeedbackEmail.intent(
        email = email,
        subject = subject,
        feedbackPrompt = feedbackPrompt,
        appText = appText,
    )
    return try {
        context.startActivity(intent)
        true
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(context, missingAppMessage, Toast.LENGTH_LONG).show()
        false
    }
}
