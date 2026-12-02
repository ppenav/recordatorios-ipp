package cl.ipp.recordatorios

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import cl.ipp.recordatorios.model.Category
import cl.ipp.recordatorios.model.Priority
import cl.ipp.recordatorios.model.Reminder
import cl.ipp.recordatorios.model.Status
import cl.ipp.recordatorios.ui.components.ReminderCard
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ReminderCardTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val reminder = Reminder(
        id = "r1",
        title = "Pagar la luz",
        category = Category.Personal,
        priority = Priority.High,
        status = Status.Pending
    )

    @Test
    fun showsTitleAndNotifiesClick() {
        var clicked = false
        composeRule.setContent { ReminderCard(reminder = reminder, onClick = { clicked = true }) }

        composeRule.onNodeWithText("Pagar la luz").assertIsDisplayed().performClick()

        assertTrue(clicked)
    }
}
