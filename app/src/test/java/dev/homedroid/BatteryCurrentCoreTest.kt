package dev.homedroid

import dev.homedroid.BatteryCurrentCore.Reading
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BatteryCurrentCoreTest {
    @Test fun gaugeIsInTenthsOfMilliamperes() {
        assertEquals(634, BatteryCurrentCore.mtkMa("6342\n"))
        assertEquals(0, BatteryCurrentCore.mtkMa("0"))
        assertNull(BatteryCurrentCore.mtkMa(""))
        assertNull(BatteryCurrentCore.mtkMa("-5"))
        assertNull(BatteryCurrentCore.mtkMa("4294967294"))
        assertNull(BatteryCurrentCore.mtkMa("n/a"))
    }

    @Test fun newestDirectionWins() {
        val on = "<5>[ 1670.1]<0> (0)[132:bat_thread_kthr][FGADC] 1,6512,0,3977,68"
        val off = "<5>[ 1660.1]<0> (0)[132:bat_thread_kthr][FGADC] 0,1656,-20,3845,50"
        assertEquals(true, BatteryCurrentCore.mtkCharging("$off\n$on"))
        assertEquals(false, BatteryCurrentCore.mtkCharging("$on\n$off\n"))
        assertNull(BatteryCurrentCore.mtkCharging(""))
        assertNull(BatteryCurrentCore.mtkCharging("[FGADC] cut off"))
    }

    @Test fun androidCurrent() {
        assertEquals(Reading(630, true), BatteryCurrentCore.fromAndroid(630_500))
        assertEquals(Reading(90, false), BatteryCurrentCore.fromAndroid(-90_000))
        assertNull(BatteryCurrentCore.fromAndroid(0))
        assertNull(BatteryCurrentCore.fromAndroid(Int.MIN_VALUE))
        assertNull("milliamperes instead of microamperes", BatteryCurrentCore.fromAndroid(630))
        assertNull(BatteryCurrentCore.fromAndroid(Int.MAX_VALUE))
    }

    @Test fun readingAge() {
        assertEquals(true, BatteryCurrentCore.due(null, 0))
        assertEquals(false, BatteryCurrentCore.due(1_000, 8_999))
        assertEquals(true, BatteryCurrentCore.due(1_000, 9_000))
        assertEquals(true, BatteryCurrentCore.usable(1_000, 31_000))
        assertEquals(false, BatteryCurrentCore.usable(1_000, 31_001))
        assertEquals(false, BatteryCurrentCore.usable(1_000, 999))
    }

    @Test fun averageAndSign() {
        assertEquals(300, BatteryCurrentCore.average(listOf(100, 200, 600)))
        assertNull(BatteryCurrentCore.average(emptyList()))
        assertEquals("+630", BatteryCurrentCore.signed(Reading(630, true)))
        assertEquals("−90", BatteryCurrentCore.signed(Reading(90, false)))
        assertEquals("90", BatteryCurrentCore.signed(Reading(90, null)))
    }
}
