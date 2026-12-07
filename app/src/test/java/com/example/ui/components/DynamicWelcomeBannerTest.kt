package com.example.ui.components

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import com.example.data.model.AppRole
import com.example.data.model.ClientProfile
import com.example.domain.BusinessLogic
import com.example.domain.GreetingPeriod
import com.example.ui.theme.MariaJoseAppTheme
import com.example.ui.viewmodel.MariaJoseUiState
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class DynamicWelcomeBannerTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `client session renders personalized Peru greeting with matching period icon`() {
        val state = MariaJoseUiState(
            isGuest = false,
            effectiveRole = AppRole.CLIENTE,
            profile = ClientProfile(nombreCliente = "Karina López"),
        )
        val expected = BusinessLogic.buildPeruGreeting("Karina López")
        val expectedDesc = when (expected.period) {
            GreetingPeriod.MORNING -> "Sol de buenos días"
            GreetingPeriod.AFTERNOON -> "Atardecer de buenas tardes"
            GreetingPeriod.NIGHT -> "Luna de buenas noches"
        }

        composeRule.setContent {
            MariaJoseAppTheme(appearance = "Claro") {
                DynamicWelcomeBanner(
                    state = state,
                    useGradientHero = false,
                    roleBadgeLabel = "TU ESPACIO EN MARÍA JOSÉ",
                )
            }
        }

        composeRule.onNodeWithTag("dynamic_welcome_banner").assertIsDisplayed()
        composeRule.onNodeWithTag("dynamic_greeting_text").assertIsDisplayed()
        composeRule.onNodeWithText(expected.fullGreeting, substring = true).assertIsDisplayed()
        composeRule.onNodeWithText("Bienvenido nuevamente a María José App.").assertIsDisplayed()
        composeRule.onNodeWithContentDescription(expectedDesc).assertIsDisplayed()
    }

    @Test
    fun `worker session displays own worker name rather than owner profile name`() {
        val state = MariaJoseUiState(
            isGuest = false,
            effectiveRole = AppRole.TRABAJADOR,
            baseAssignedRole = AppRole.TRABAJADOR,
            staffSessionUsername = "vendedor1",
            staffSessionDisplayName = "Juan Mendoza",
            profile = ClientProfile(nombreCliente = "Ana Dueña"),
            authenticatedDisplayName = "Ana Dueña",
        )

        composeRule.setContent {
            MariaJoseAppTheme(appearance = "Oscuro") {
                DynamicWelcomeBanner(
                    state = state,
                    useGradientHero = true,
                    roleBadgeLabel = "PANEL TRABAJADOR · MARÍA JOSÉ",
                )
            }
        }

        composeRule.onNodeWithText("Juan!", substring = true).assertIsDisplayed()
        composeRule.onNodeWithText("PANEL TRABAJADOR · MARÍA JOSÉ").assertIsDisplayed()
    }
}
