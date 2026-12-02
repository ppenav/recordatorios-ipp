package cl.ipp.recordatorios

import androidx.lifecycle.SavedStateHandle
import cl.ipp.recordatorios.model.Category
import cl.ipp.recordatorios.model.Priority
import cl.ipp.recordatorios.navigation.Routes
import cl.ipp.recordatorios.ui.form.ReminderFormViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class ReminderFormViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val repository = FakeReminderRepository()

    private fun newViewModel(id: String? = null) =
        ReminderFormViewModel(SavedStateHandle(if (id == null) emptyMap() else mapOf(Routes.ARG_ID to id)), repository)

    private fun ReminderFormViewModel.fillValid() {
        onTitleChange("Pagar la luz")
        onCategoryChange(Category.Personal)
        onPriorityChange(Priority.High)
    }

    @Test
    fun shortTitleShowsErrorAndBlocksSave() {
        val viewModel = newViewModel()
        viewModel.onTitleChange("  ab ")
        viewModel.onCategoryChange(Category.Work)
        viewModel.onPriorityChange(Priority.Low)

        val state = viewModel.uiState.value
        assertNotNull(state.titleError)
        assertFalse(state.canSave)
    }

    @Test
    fun descriptionLongerThan200IsRejected() {
        val viewModel = newViewModel()
        viewModel.fillValid()
        viewModel.onDescriptionChange("a".repeat(201))

        assertNotNull(viewModel.uiState.value.descriptionError)
        assertFalse(viewModel.uiState.value.canSave)
    }

    @Test
    fun validFormSavesTrimmedReminder() {
        val viewModel = newViewModel()
        viewModel.onTitleChange("  Pagar la luz  ")
        viewModel.onCategoryChange(Category.Personal)
        viewModel.onPriorityChange(Priority.High)

        assertTrue(viewModel.uiState.value.canSave)
        viewModel.save()

        assertTrue(viewModel.uiState.value.saved)
        val saved = repository.reminders.value.single()
        assertEquals("Pagar la luz", saved.title)
        assertNull(saved.description)
    }

    @Test
    fun saveErrorIsShownAndFormCanRetry() {
        repository.failOnSave = true
        val viewModel = newViewModel()
        viewModel.fillValid()
        viewModel.save()

        val state = viewModel.uiState.value
        assertNotNull(state.saveError)
        assertFalse(state.saved)
        assertFalse(state.isSaving)
        assertTrue(state.canSave)
    }

    @Test
    fun editingLoadsExistingReminder() {
        val creator = newViewModel()
        creator.fillValid()
        creator.save()
        val id = repository.reminders.value.single().id

        val editor = newViewModel(id)

        val state = editor.uiState.value
        assertTrue(state.isEditing)
        assertEquals("Pagar la luz", state.title)
        assertEquals(Category.Personal, state.category)
    }
}
