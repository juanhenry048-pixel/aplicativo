package com.example.domain

import com.example.data.model.AppRole
import com.example.data.model.ClientProfile
import com.example.ui.components.resolveActiveGreetingName
import com.example.ui.viewmodel.MariaJoseUiState
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

class PeruGreetingTest {

    private lateinit var originalDefaultTimeZone: TimeZone

    @Before
    fun saveTimeZone() {
        originalDefaultTimeZone = TimeZone.getDefault()
        // Force a completely different server/device timezone to verify strict America/Lima resolution
        TimeZone.setDefault(TimeZone.getTimeZone("Asia/Tokyo"))
    }

    @After
    fun restoreTimeZone() {
        TimeZone.setDefault(originalDefaultTimeZone)
    }

    private fun limaTimeMillis(hour: Int, minute: Int): Long {
        val cal = Calendar.getInstance(TimeZone.getTimeZone("America/Lima")).apply {
            set(Calendar.YEAR, 2026)
            set(Calendar.MONTH, Calendar.NOVEMBER)
            set(Calendar.DAY_OF_MONTH, 30)
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return cal.timeInMillis
    }

    @Test
    fun buildPeruGreeting_resolvesMorningBoundary0000And1159() {
        val midnight = BusinessLogic.buildPeruGreeting("María López", nowMillis = limaTimeMillis(0, 0))
        assertEquals(GreetingPeriod.MORNING, midnight.period)
        assertEquals("¡Buenos días, María!", midnight.fullGreeting)
        assertEquals("00:00 (Perú)", midnight.limaTimeLabel)

        val beforeNoon = BusinessLogic.buildPeruGreeting("juan carlos", nowMillis = limaTimeMillis(11, 59))
        assertEquals(GreetingPeriod.MORNING, beforeNoon.period)
        assertEquals("¡Buenos días, Juan!", beforeNoon.fullGreeting)
    }

    @Test
    fun buildPeruGreeting_resolvesAfternoonBoundary1200And1859() {
        val noon = BusinessLogic.buildPeruGreeting("Juan Pérez", nowMillis = limaTimeMillis(12, 0))
        assertEquals(GreetingPeriod.AFTERNOON, noon.period)
        assertEquals("¡Buenas tardes, Juan!", noon.fullGreeting)

        val sunset = BusinessLogic.buildPeruGreeting("Sra. Karina Mendoza", nowMillis = limaTimeMillis(18, 59))
        assertEquals(GreetingPeriod.AFTERNOON, sunset.period)
        assertEquals("¡Buenas tardes, Karina!", sunset.fullGreeting)
    }

    @Test
    fun buildPeruGreeting_resolvesNightBoundary1900And2359() {
        val evening = BusinessLogic.buildPeruGreeting("Karina Vega", nowMillis = limaTimeMillis(19, 0))
        assertEquals(GreetingPeriod.NIGHT, evening.period)
        assertEquals("¡Buenas noches, Karina!", evening.fullGreeting)

        val lateNight = BusinessLogic.buildPeruGreeting("Ana Torres", nowMillis = limaTimeMillis(23, 59))
        assertEquals(GreetingPeriod.NIGHT, lateNight.period)
        assertEquals("¡Buenas noches, Ana!", lateNight.fullGreeting)
    }

    @Test
    fun buildPeruGreeting_fallsBackWithoutErrorForPlaceholdersEmailsCodesAndGuests() {
        val placeholders = listOf(
            "",
            "   ",
            "Visitante",
            "María José Admin",
            "Cliente María José",
            "Administrador Principal",
            "caja01",
            "usuario@gmail.com",
        )
        placeholders.forEach { raw ->
            val morning = BusinessLogic.buildPeruGreeting(raw, nowMillis = limaTimeMillis(9, 15))
            assertEquals("Failed for '$raw'", "¡Buenos días!", morning.fullGreeting)
            assertEquals("", morning.firstName)
        }

        val guestGreeting = BusinessLogic.buildPeruGreeting(
            rawName = "María Fernanda",
            nowMillis = limaTimeMillis(20, 30),
            isGuest = true,
        )
        assertEquals("¡Buenas noches!", guestGreeting.fullGreeting)
        assertEquals("Bienvenido a María José App.", guestGreeting.subtitle)
    }

    @Test
    fun resolveActiveGreetingName_isolatesPerSessionRoleAndPreventsLeakage() {
        val guestState = MariaJoseUiState(
            isGuest = true,
            effectiveRole = AppRole.CLIENTE,
            profile = ClientProfile(nombreCliente = "Ana Dueña"),
            authenticatedDisplayName = "Ana Dueña",
        )
        assertEquals("", resolveActiveGreetingName(guestState))

        val workerCodeState = MariaJoseUiState(
            isGuest = false,
            effectiveRole = AppRole.TRABAJADOR,
            baseAssignedRole = AppRole.TRABAJADOR,
            staffSessionUsername = "caja01",
            staffSessionDisplayName = "caja01",
            profile = ClientProfile(nombreCliente = "Ana Dueña"),
            authenticatedDisplayName = "",
        )
        assertEquals("", resolveActiveGreetingName(workerCodeState))

        val namedWorkerState = workerCodeState.copy(
            staffSessionDisplayName = "Juan Pérez",
        )
        assertEquals("Juan Pérez", resolveActiveGreetingName(namedWorkerState))

        val clientState = MariaJoseUiState(
            isGuest = false,
            effectiveRole = AppRole.CLIENTE,
            profile = ClientProfile(nombreCliente = "Karina Flores"),
            authenticatedDisplayName = "Karina",
        )
        assertEquals("Karina Flores", resolveActiveGreetingName(clientState))
    }
}
