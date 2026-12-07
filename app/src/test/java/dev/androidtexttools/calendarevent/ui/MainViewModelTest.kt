package dev.androidtexttools.calendarevent.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class MainViewModelTest {
    @Test
    fun clearUserContentDropsTextAfterTheCalendarEventIsCreated() {
        val viewModel = MainViewModel()
        viewModel.onInputChanged("Dinner on Friday at 6pm")

        viewModel.clearUserContent()

        assertEquals("", viewModel.uiState.value.inputText)
        assertFalse(viewModel.uiState.value.isHtmlInput)
        assertFalse(viewModel.uiState.value.entryFromShare)
        assertNull(viewModel.uiState.value.lastOutcome)
        assertNull(viewModel.uiState.value.lastNoDateReason)
    }
}
