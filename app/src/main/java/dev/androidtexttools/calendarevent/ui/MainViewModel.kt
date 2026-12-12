package dev.androidtexttools.calendarevent.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.androidtexttools.calendarevent.parser.EventTextParser
import dev.androidtexttools.calendarevent.parser.ParseOptions
import dev.androidtexttools.calendarevent.parser.ParseOutcome
import dev.androidtexttools.calendarevent.parser.ParsedEvent
import dev.androidtexttools.calendarevent.share.ShareIntentHandler
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.datetime.Instant
import kotlinx.datetime.TimeZone

class MainViewModel : ViewModel() {
    private val _uiState = MutableStateFlow(MainUiState())
    val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()

    private val _effects = MutableSharedFlow<MainEffect>(extraBufferCapacity = 1)
    val effects: SharedFlow<MainEffect> = _effects.asSharedFlow()

    fun onInputChanged(text: String) {
        _uiState.update { it.copy(inputText = text, isHtmlInput = false) }
    }

    fun dismissNoDateDialog() {
        _uiState.update { it.copy(showNoDateDialog = false) }
    }

    fun confirmNoDateDialog() {
        _uiState.update { it.copy(showNoDateDialog = false) }
    }

    fun cancelNoDateDialogFromShare() {
        _uiState.update { it.copy(showNoDateDialog = false) }
        viewModelScope.launch { _effects.emit(MainEffect.FinishActivity) }
    }

    fun handleIncomingIntent(intent: android.content.Intent?) {
        val payload = ShareIntentHandler.readSendPayload(intent) ?: return
        _uiState.update {
            it.copy(
                inputText = payload.text,
                isHtmlInput = payload.isHtml,
                shareSubject = payload.subject,
                entryFromShare = true,
            )
        }
        parse(trigger = ParseTrigger.ShareAuto)
    }

    fun createEventFromInput() {
        parse(trigger = ParseTrigger.UserAction)
    }

    /** Drops text the user typed, pasted, or shared once it has been handed to the calendar app. */
    fun clearUserContent() {
        _uiState.update {
            it.copy(
                inputText = "",
                isHtmlInput = false,
                shareSubject = null,
                showNoDateDialog = false,
                lastNoDateReason = null,
                lastOutcome = null,
                entryFromShare = false,
            )
        }
    }

    private fun parseOptions(): ParseOptions =
        ParseOptions(
            referenceInstant = Instant.fromEpochMilliseconds(System.currentTimeMillis()),
            timeZone = TimeZone.currentSystemDefault(),
            locale = Locale.getDefault(),
        )

    private fun parse(trigger: ParseTrigger) {
        val text = _uiState.value.inputText.trim()
        if (text.isEmpty()) return
        viewModelScope.launch {
            _uiState.update { it.copy(isParsing = true, lastNoDateReason = null) }
            val isHtml = _uiState.value.isHtmlInput
            val outcome = withContext(Dispatchers.Default) {
                EventTextParser(parseOptions()).parse(text, isHtml = isHtml)
            }
            val subject = _uiState.value.shareSubject
            when (outcome) {
                is ParseOutcome.Ready -> {
                    val event = ShareIntentHandler.withSubjectInDescription(outcome.event, subject)
                    _uiState.update {
                        it.copy(isParsing = false, lastOutcome = ParseOutcome.Ready(event))
                    }
                    _effects.emit(
                        MainEffect.OpenCalendar(
                            event = event,
                            finishActivityOnSuccess = trigger == ParseTrigger.ShareAuto,
                        ),
                    )
                }

                is ParseOutcome.NoCalendarDate -> {
                    val event = ShareIntentHandler.withSubjectInDescription(outcome.event, subject)
                    _uiState.update {
                        it.copy(
                            isParsing = false,
                            lastOutcome = ParseOutcome.NoCalendarDate(event, outcome.reason),
                            lastNoDateReason = outcome.reason,
                            showNoDateDialog = true,
                        )
                    }
                    if (trigger == ParseTrigger.ShareAuto) {
                        // Dialog stays open; Cancel finishes, OK keeps text in editor.
                    }
                }
            }
        }
    }
}

data class MainUiState(
    val inputText: String = "",
    val isHtmlInput: Boolean = false,
    /** From share EXTRA_SUBJECT; appended to calendar description, not used for parsing. */
    val shareSubject: String? = null,
    val isParsing: Boolean = false,
    val showNoDateDialog: Boolean = false,
    val lastNoDateReason: String? = null,
    val lastOutcome: ParseOutcome? = null,
    val entryFromShare: Boolean = false,
)

sealed interface MainEffect {
    data class OpenCalendar(
        val event: ParsedEvent,
        val finishActivityOnSuccess: Boolean,
    ) : MainEffect

    data object FinishActivity : MainEffect

    data class ShowMessage(val message: String) : MainEffect
}

private enum class ParseTrigger {
    ShareAuto,
    UserAction,
}