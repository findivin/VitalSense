package com.example.chs

import android.content.Context
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.hasSetTextAction
import androidx.datastore.preferences.preferencesDataStoreFile
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.chs.di.DefaultAppContainer
import com.example.chs.domain.SensorInfo
import com.example.chs.ui.measure.PhoneOxygenScreen
import com.example.chs.ui.measure.PhoneOxygenUiState
import com.example.chs.ui.navigation.AppNavHost
import com.example.chs.ui.navigation.Routes
import kotlinx.coroutines.flow.first
import com.example.chs.ui.theme.CHSTheme
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.util.UUID

/** Navigarea prin aplicatie, cu o baza de date si setari separate de cele reale. */
@RunWith(AndroidJUnit4::class)
class NavigationTest {
    @get:Rule
    val compose = createComposeRule()
    private val context: Context = InstrumentationRegistry.getInstrumentation().targetContext
    private val id = UUID.randomUUID().toString()
    private val db = "navigation_test_$id.db"
    private val prefs = "navigation_test_$id"

    @Before
    fun start() {
        val container = DefaultAppContainer(context, db, prefs, legacyPreferencesName = null)
        compose.setContent { CHSTheme { AppNavHost(container) } }
        // Prima populare a bazei cu datele demonstrative poate dura pe un emulator rece.
        compose.waitUntil(30_000) { compose.onAllNodesWithText("Profil personal").fetchSemanticsNodes().isNotEmpty() }
    }

    @After
    fun cleanup() {
        context.deleteDatabase(db)
        context.preferencesDataStoreFile(prefs).delete()
    }

    private fun waitFor(text: String, substring: Boolean = false) =
        compose.waitUntil(5_000) { compose.onAllNodesWithText(text, substring = substring).fetchSemanticsNodes().isNotEmpty() }

    @Test
    fun waterCanBeLoggedAndReviewedWithoutSensors() {
        compose.onNodeWithText("Apă").performScrollTo().performClick()
        waitFor("+ 250 ml")
        repeat(2) { compose.onNodeWithText("+ 250 ml").performClick() }
        waitFor("500")
        compose.onNodeWithContentDescription("Perioada anterioară").performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithText("Astăzi").fetchSemanticsNodes().isEmpty() }
        compose.onNodeWithContentDescription("Opțiuni apă").performClick()
        compose.onNodeWithText("Dimensiunea cănii").performClick()
        compose.onNode(hasSetTextAction()).performTextReplacement("750")
        compose.onNodeWithText("Salvează").performClick()
        waitFor("+ 750 ml")
        compose.onNodeWithText("+ 750 ml").performClick()
        waitFor("750")
        compose.onNodeWithContentDescription("Perioada următoare").performClick()
        waitFor("500")
        compose.onNodeWithContentDescription("Istoric apă").performClick()
        waitFor("625 ml")
        compose.onNodeWithText("Săptămâni").performClick()
        compose.onNodeWithText("Luni").performClick()
        compose.onNodeWithContentDescription("Înapoi").performClick()
        waitFor("500")
    }

    @Test
    fun homeShowsDeviceAndBothMetrics() {
        compose.onNodeWithText("VitalSense").assertExists()
        compose.onNodeWithText("Puls").assertExists()
        compose.onNodeWithText("Oxigen (SpO₂)").assertExists()
        compose.onAllNodesWithText("Nicio măsurătoare").assertCountEquals(2)
    }

    @Test
    fun opensEachHistoryAndReturnsHome() {
        compose.onNodeWithText("Oxigen (SpO₂)").performClick()
        waitFor("Saturație medie")
        compose.onNodeWithContentDescription("Înapoi").performClick()
        waitFor("Nicio măsurătoare")

        compose.onNodeWithText("Puls").performClick()
        waitFor("Puls mediu")
        compose.onNodeWithContentDescription("Înapoi").performClick()
        waitFor("Nicio măsurătoare")
    }

    @Test
    fun sampleProfileShowsValuesInHistory() {
        compose.onAllNodesWithText("Profil personal")[1].performClick()
        compose.onNodeWithText("Andrei Ionescu").performClick()
        waitFor("Telefon", substring = true)

        compose.onNodeWithText("Oxigen (SpO₂)").performClick()
        waitFor("ULTIMELE MĂSURĂTORI")
        listOf("Săptămâni", "Luni", "Zile").forEach {
            compose.onNodeWithText(it).performClick()
            waitFor(" măsurători •", substring = true)
        }
    }

    @Test
    fun profileChoiceIsSharedBetweenScreens() {
        compose.onAllNodesWithText("Profil personal")[1].performClick()
        compose.onNodeWithText("Maria Stan").performClick()
        waitFor("Maria Stan")
        compose.onNodeWithText("Puls").performClick()
        waitFor("Puls mediu")
        compose.onNodeWithText("Maria Stan").assertExists()
    }

    @Test
    fun bottomBarOpensLiveAndSettings() {
        compose.onNodeWithText("Live").performClick()
        waitFor("Monitorizare live")
        compose.onNodeWithText("Dispozitivul nu este conectat").assertExists()

        compose.onNodeWithText("Setări").performClick()
        waitFor("Temă")
        compose.onNodeWithText("Întunecată").assertExists()
        compose.onNodeWithText("Reia ghidul de început").assertExists()

        compose.onNodeWithText("Acasă").performClick()
        waitFor("Nicio măsurătoare")
    }

    @Test
    fun temperatureAndActivityAskForTheDevice() {
        compose.onNodeWithText("Temperatură").performClick()
        waitFor("Temperatura pielii")
        compose.onNodeWithText("Dispozitivul nu este conectat").assertExists()
        compose.onNodeWithContentDescription("Înapoi").performClick()

        waitFor("Activitate")
        compose.onAllNodesWithText("Activitate")[0].performClick()
        waitFor("Cum se calculează")
        compose.onNodeWithText("Dispozitivul nu este conectat").assertExists()
    }

    @Test
    fun measureOffersPhoneAndDeviceSources() {
        compose.onNodeWithText("Puls").performClick()
        waitFor("+ Măsoară")
        compose.onNodeWithText("+ Măsoară").performClick()
        compose.onNodeWithText("Senzorul telefonului").assertExists()
        compose.onNodeWithText("Dispozitivul VitalSense").performClick()
        waitFor("Puls • VitalSense")
    }
}

@RunWith(AndroidJUnit4::class)
class PhoneOxygenScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private val sensors = listOf(SensorInfo("LSM6DSO Accelerometer", "android.sensor.accelerometer", 1))

    @Test
    fun showsInstructionsAndSensorDiagnostics() {
        compose.setContent {
            CHSTheme { PhoneOxygenScreen(PhoneOxygenUiState(listening = true), sensors, "IR: test", onBack = {}, onRetry = {}, onSave = {}) }
        }
        compose.onNodeWithText("Măsurare oxigen (SpO₂)").assertExists()
        compose.onNodeWithText("Acoperiți complet senzorul", substring = true).assertExists()
        compose.onNodeWithText("Senzori detectați", substring = true).performClick()
        compose.onNodeWithText("LSM6DSO Accelerometer", substring = true).assertExists()
    }

    @Test
    fun backButtonCallsBack() {
        var back = false
        compose.setContent {
            CHSTheme { PhoneOxygenScreen(PhoneOxygenUiState(), sensors, "", onBack = { back = true }, onRetry = {}, onSave = {}) }
        }
        compose.onNodeWithContentDescription("Înapoi").performClick()
        compose.runOnIdle { assertTrue(back) }
    }
}

@RunWith(AndroidJUnit4::class)
class OnboardingTest {
    @get:Rule
    val compose = createComposeRule()
    private val context: Context = InstrumentationRegistry.getInstrumentation().targetContext
    private val id = UUID.randomUUID().toString()

    @After
    fun cleanup() {
        context.deleteDatabase("onboarding_test_$id.db")
        context.preferencesDataStoreFile("onboarding_test_$id").delete()
    }

    @Test
    fun walksThroughPagesAndOpensHome() {
        val container = DefaultAppContainer(context, "onboarding_test_$id.db", "onboarding_test_$id", legacyPreferencesName = null)
        compose.setContent { CHSTheme { AppNavHost(container, startDestination = Routes.ONBOARDING) } }

        compose.onNodeWithText("Bun venit la VitalSense").assertExists()
        compose.onNodeWithText("Continuă").performClick()
        compose.waitUntil(3_000) { compose.onAllNodesWithText("Două moduri de măsurare").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Continuă").performClick()
        compose.waitUntil(3_000) { compose.onAllNodesWithText("Începe").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Începe").performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithText("Nicio măsurătoare").fetchSemanticsNodes().isNotEmpty() }
        compose.runOnIdle {
            kotlinx.coroutines.runBlocking { assertTrue(container.preferences.onboardingDone.first()) }
        }
    }
}
