package dev.androidtexttools.calendarevent

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import dev.androidtexttools.calendarevent.calendar.CalendarEventIntentFactory
import dev.androidtexttools.calendarevent.ui.MainEffect
import dev.androidtexttools.calendarevent.ui.MainScreen
import dev.androidtexttools.calendarevent.ui.MainViewModel
import dev.androidtexttools.calendarevent.ui.theme.CalendarEventFromTextTheme
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private val viewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        collectEffects()
        if (savedInstanceState == null) {
            viewModel.handleIncomingIntent(intent)
        }
        setContent {
            val state by viewModel.uiState.collectAsStateWithLifecycle()
            CalendarEventFromTextTheme {
                Scaffold(
                    modifier = Modifier.fillMaxSize(),
                    containerColor = MaterialTheme.colorScheme.background,
                ) { innerPadding ->
                    MainScreen(
                        state = state,
                        onInputChanged = viewModel::onInputChanged,
                        onPasteFromClipboard = { text ->
                            if (text.isNotEmpty()) {
                                viewModel.onInputChanged(text)
                            }
                        },
                        onCreateEvent = viewModel::createEventFromInput,
                        onNoDateDismiss = viewModel::dismissNoDateDialog,
                        onNoDateConfirm = viewModel::confirmNoDateDialog,
                        onNoDateCancelFromShare = viewModel::cancelNoDateDialogFromShare,
                        modifier = Modifier.padding(innerPadding),
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        viewModel.handleIncomingIntent(intent)
    }

    private fun collectEffects() {
        lifecycleScope.launch {
            viewModel.effects.collectLatest { effect ->
                when (effect) {
                    is MainEffect.OpenCalendar -> {
                        when (val result = CalendarEventIntentFactory.launchNewEvent(this@MainActivity, effect.event)) {
                            CalendarEventIntentFactory.LaunchResult.Started -> {
                                viewModel.clearUserContent()
                                if (effect.finishActivityOnSuccess) finish()
                            }
                            CalendarEventIntentFactory.LaunchResult.NoCalendarApp -> {
                                Toast.makeText(
                                    this@MainActivity,
                                    getString(R.string.error_no_calendar_app),
                                    Toast.LENGTH_LONG,
                                ).show()
                            }
                            CalendarEventIntentFactory.LaunchResult.NoResolvableDate -> {
                                Toast.makeText(
                                    this@MainActivity,
                                    getString(R.string.no_date_title),
                                    Toast.LENGTH_SHORT,
                                ).show()
                            }
                        }
                    }

                    is MainEffect.FinishActivity -> finish()

                    is MainEffect.ShowMessage -> {
                        Toast.makeText(this@MainActivity, effect.message, Toast.LENGTH_LONG).show()
                    }
                }
            }
        }
    }
}