package com.horizonloop.a2ui.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class DateLocaleTest {
    private val kinds = listOf(MomentKind.Date, MomentKind.Time, MomentKind.DateTime)
    private val iso = listOf("2026-12-24", "14:30", "2026-12-24T14:30")

    /**
     * Chromium's inputs for `2026-12-24`, `14:30` and `2026-12-24T14:30` (de-DE and ro-RO shot with `--lang`; en-US
     * and en-GB from macOS's patterns, which the others show Chromium follows).
     */
    @Test
    fun showsMomentsAsChromiumDoes() {
        val cases = listOf(
            "en-US" to listOf("12/24/2026", "02:30 PM", "12/24/2026, 02:30 PM"),
            "en-GB" to listOf("24/12/2026", "14:30", "24/12/2026, 14:30"),
            "de-DE" to listOf("24.12.2026", "14:30", "24.12.2026, 14:30"),
            "ro-RO" to listOf("24.12.2026", "14:30", "24.12.2026, 14:30"),
            "fr-FR" to listOf("24/12/2026", "14:30", "24/12/2026 14:30"),
            "ko-KR" to listOf("2026. 12. 24.", "오후 02:30", "2026. 12. 24. 오후 02:30"),
            "fi-FI" to listOf("24.12.2026", "14.30", "24.12.2026 klo 14.30"),
        )
        for ((tag, shown) in cases) {
            val locale = DateLocale.forTag(tag)
            for (i in kinds.indices) assertEquals(shown[i], locale.format(kinds[i], iso[i]), "$tag ${kinds[i]}")
        }
        val us = DateLocale.forTag("en-US")
        assertEquals("03/04/2026", us.format(MomentKind.Date, "2026-03-04"))
        assertEquals("12:05 AM", us.format(MomentKind.Time, "00:05"))
        assertEquals("09:05:30 AM", us.format(MomentKind.Time, "09:05:30"))
        assertEquals("09:05:30", DateLocale.forTag("de-DE").format(MomentKind.Time, "09:05:30"))
        for (bad in listOf("2026-02-30", "24.12.2026", "2026-12-24T14:30", "")) {
            assertNull(us.format(MomentKind.Date, bad), bad)
        }
        assertNull(us.format(MomentKind.Time, "14:30Z"))
        assertNull(us.format(MomentKind.DateTime, "2026-12-24"))
    }

    @Test
    fun readsTheShownFormAndIsoBack() {
        val cases = listOf(
            "en-US" to listOf("12/24/2026", "2:30 pm", "12/24/2026, 02:30 PM"),
            "en-GB" to listOf("24/12/2026", "14:30", "24/12/2026, 14:30"),
            "de-DE" to listOf("24.12.2026", "14:30", "24.12.2026, 14:30"),
            "ro-RO" to listOf("24.12.2026", "14:30", "24.12.2026 14:30"),
        )
        for ((tag, typed) in cases) {
            val locale = DateLocale.forTag(tag)
            for (i in kinds.indices) {
                assertEquals(iso[i], locale.parse(kinds[i], typed[i]), "$tag ${typed[i]}")
                assertEquals(iso[i], locale.parse(kinds[i], iso[i]), "$tag ${iso[i]}")
                val shown = locale.format(kinds[i], iso[i])!!
                assertEquals(iso[i], locale.parse(kinds[i], shown), "$tag $shown")
            }
        }
        val us = DateLocale.forTag("en-US")
        assertEquals("2026-03-04", us.parse(MomentKind.Date, "3/4/2026"))
        assertEquals("00:05", us.parse(MomentKind.Time, "12:05 AM"))
        assertEquals("14:30", us.parse(MomentKind.Time, "14:30"))
        assertEquals("09:05:30", us.parse(MomentKind.Time, "09:05:30 AM"))
        val de = DateLocale.forTag("de-DE")
        for (bad in listOf("24.12.26", "31.02.2026", "24.12", "24.12.2026x", "morgen", "24.12.2026, 14:30")) {
            assertNull(de.parse(MomentKind.Date, bad), bad)
        }
        assertNull(de.parse(MomentKind.Time, "25:00"))
        assertNull(us.parse(MomentKind.Time, "13:00 PM"))
        val fi = DateLocale.forTag("fi-FI")
        assertEquals("2026-12-24T14:30", fi.parse(MomentKind.DateTime, "24.12.2026 klo 14.30"))
    }

    @Test
    fun placeholdersFollowThePattern() {
        val us = DateLocale.forTag("en-US")
        assertEquals("mm/dd/yyyy", us.placeholder(MomentKind.Date))
        assertEquals("--:-- --", us.placeholder(MomentKind.Time))
        assertEquals("mm/dd/yyyy, --:-- --", us.placeholder(MomentKind.DateTime))
        val de = DateLocale.forTag("de-DE")
        assertEquals("dd.mm.yyyy", de.placeholder(MomentKind.Date))
        assertEquals("dd.mm.yyyy, --:--", de.placeholder(MomentKind.DateTime))
        assertEquals("dd/mm/yyyy", DateLocale.forTag("en-GB").placeholder(MomentKind.Date))
        assertEquals("--:--", DateLocale.forTag("ro-RO").placeholder(MomentKind.Time))
        assertEquals("--:-- ----", DateLocale.forTag("es-US").placeholder(MomentKind.Time))
    }

    /**
     * Names as the system and the pins give them; region settings take the date and time patterns, the language the
     * glue and day periods (macOS: `en_US@rg=rozzzz` is `dd.MM.y`, `HH:mm`; `de_DE@rg=uszzzz` is `M/d/yy, h:mm a`).
     */
    @Test
    fun readsLocaleNames() {
        fun date(tag: String) = DateLocale.forTag(tag).format(MomentKind.DateTime, "2026-12-24T14:30")!!
        assertEquals("24.12.2026, 14:30", date("en_US@rg=rozzzz"))
        assertEquals("24.12.2026, 14:30", date("en-US-u-rg-rozzzz"))
        assertEquals("12/24/2026, 02:30 PM", date("de_DE@rg=uszzzz"))
        assertEquals("24/12/2026 14:30", date("fr_FR@rg=gbzzzz"))
        assertEquals("24.12.2026, 14:30", date("de_DE.UTF-8"))
        assertEquals("24.12.2026, 14:30", date("de"))
        assertEquals("12/24/2026, 02:30 PM", date("en"))
        assertEquals("24.12.2026, 14:30", date("en-RO"))
        assertEquals("24/12/2026, 14:30", date("en-Latn-GB"))
        assertEquals("12/24/2026, 02:30 PM", date("C"))
        assertEquals("12/24/2026, 02:30 PM", date(""))
        assertEquals("12/24/2026, 02:30 PM", date("xx-YY"))
    }

    @Test
    fun picksKinds() {
        assertEquals(MomentKind.DateTime, MomentKind.of(enableDate = true, enableTime = true))
        assertEquals(MomentKind.Time, MomentKind.of(enableDate = false, enableTime = true))
        assertEquals(MomentKind.Date, MomentKind.of(enableDate = false, enableTime = false))
    }
}
