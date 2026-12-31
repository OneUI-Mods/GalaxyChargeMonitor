package dev.ryuya.galaxycharge

import org.junit.Assert.*
import org.junit.Test

class TelemetryTest {
    private fun property(key: String, vararg cells: Int): Property {
        val bytes = java.nio.ByteBuffer.allocate(cells.size * 4)
        cells.forEach { bytes.putInt(it) }
        return Property(key, bytes.array())
    }

    @Test
    fun hysteresisNoteRequiresAnActualBatteryTemperatureBoundary() {
        val wired = "battery,wire_normal_warm_thresh"
        val wireless = "battery,wireless_cold_cool3_thresh"
        assertTrue(Catalog(listOf(property(wired, 420))).hasBatteryZoneThresholds)
        assertTrue(Catalog(listOf(property(wireless, -50))).hasBatteryZoneThresholds)
        assertFalse(Catalog().hasBatteryZoneThresholds)
        for (item in listOf(
            property(wired), property(wired, 321, 345), property(wired, 20000),
            property("battery,temp_table_LRP_NORMAL", *IntArray(12)),
            property("battery,wire_warm_current", 500), property("other,wire_normal_warm_thresh", 315),
        )) assertFalse(item.key, Catalog(listOf(item)).hasBatteryZoneThresholds)
    }

    @Test
    fun interpretsOnlyKnownLrpLayoutsAndKeepsRawUnsignedValues() {
        val cells = intArrayOf(410, 400, 380, 370, 390, 375, 370, 355, 2000, 4000, 1200, 2400)
        val table = property("battery,temp_table_LRP_NORMAL", *cells)
        assertEquals(LrpThresholds(38.0, 37.0, 41.0, 40.0, null), LrpThresholds.from(table, false))
        assertEquals(LrpThresholds(37.0, 35.5, 39.0, 37.5, null), LrpThresholds.from(table, true))
        assertNull(LrpThresholds.from(property(table.key, 385, 365), false))
        assertNull(LrpThresholds.from(property("battery,other_temp_table_LRP", *cells), false))
        cells[0] = 65535
        assertNull(LrpThresholds.from(property(table.key, *cells), false))
        val low = property("battery,tx_low_threshold", -50)
        assertEquals(listOf(-5.0), low.temperaturesCelsius())
        assertEquals("-50", low.display())
        assertEquals("-50, 300", property("battery,temp_table_data", -50, 300).display())
        assertEquals("-50", property("battery,wire_cold_cool3_thresh", -50).display())
        assertEquals(listOf(4294967246L), low.numbers())
    }

    @Test
    fun prefersExplicitMicroampsWithoutRescalingSmallCurrentsOrOverwritingRawData() {
        val root = Snapshot(1, mapOf(
            "voltage_now" to "4200000", "batt_current_ua_now" to "-1000000", "current_now" to "-1000",
            "capacity" to "75", "temp" to "252", "status" to "Discharging",
        ), true)
        val merged = root.withAndroidFields(mapOf(
            "current_now" to "2000000", "status" to "Charging", "temp" to "300", "capacity" to "40",
        ))
        assertEquals(root.fields, merged.fields)
        assertEquals(-4.2, merged.batteryWatts()!!, 0.0001)
        val generic = root.copy(fields = root.fields - "batt_current_ua_now")
        assertEquals(-0.0042, generic.batteryWatts()!!, 0.000001)
        val zero = generic.withAndroidFields(mapOf("current_now" to "0"))
        assertEquals(0.0, zero.batteryWatts()!!, 0.0)
        assertEquals("-1000", zero.fields["current_now"])
        assertEquals("0", zero.fields["android_current_now"])
    }

    @Test
    fun supplementsMissingBatteryFieldsWithoutReplacingDriverControls() {
        val root = Snapshot(1, mapOf(
            "batt_voltage_now" to "4100000", "voltage_now" to "0", "capacity" to "-1",
            "batt_temp" to "-25", "temp" to "UNAVAILABLE", "batt_current_ua_now" to "invalid",
            "voter_status" to "FCC: VOTER_CHG_TEMP: en=1 v=1500\nFCC: voter=VOTER_CHG_TEMP type=Min v=1500",
        ), true)
        val merged = root.withAndroidFields(mapOf(
            "current_now" to "1000000", "voltage_now" to "4200000", "capacity" to "80",
            "temp" to "300", "status" to "Charging", "android_plugged" to "1",
        ))
        assertEquals(4.1, merged.batteryWatts()!!, 0.0001)
        assertEquals(-2.5, merged.temperature("temp")!!, 0.0)
        assertEquals(80.0, merged.capacityPercent!!, 0.0)
        assertEquals("1", merged.text("android_plugged"))
        assertEquals(ChargeReason.THERMAL, ChargeAssessment.from(merged, emptyList()).reason)
        val partial = Snapshot(2, emptyMap(), true).withAndroidFields(mapOf(
            "temp" to "318", "voltage_now" to "3850000", "current_now" to Int.MIN_VALUE.toString(),
        ))
        assertEquals(31.8, partial.temperature("temp")!!, 0.0)
        assertEquals(3850000.0, partial.voltageMicrovolts!!, 0.0)
        assertNull(partial.batteryWatts())
    }

    @Test
    fun batteryLevelUsesTheReportedScaleAndRejectsUnknownValues() {
        assertEquals(25, batteryLevelPercent(2, 8))
        assertEquals(33, batteryLevelPercent(1, 3))
        assertEquals(0, batteryLevelPercent(0, 8))
        assertEquals(100, batteryLevelPercent(Int.MAX_VALUE, Int.MAX_VALUE))
        assertNull(batteryLevelPercent(5, 0))
        assertNull(batteryLevelPercent(-1, 100))
        assertNull(batteryLevelPercent(9, 8))
    }

    @Test
    fun separatesBatteryPowerFromControlLimitsAndKeepsDischargeSign() {
        val s = Snapshot(0, mapOf("voltage_now" to "4200000", "current_now" to "-1000000"), true)
        assertEquals(-4.2, s.batteryWatts()!!, 0.0001)
        assertNull(
            s.copy(fields = mapOf("voltage_now" to "0", "current_now" to "2000000")).batteryWatts()
        )
        assertNull(s.copy(fields = mapOf("temp" to "NaN")).temperature("temp"))
    }

    @Test
    fun parsesAllActiveVotesAndIdentifiesTheWinningOne() {
        val votes =
            VoteParser.parse(
                "FCC: VOTER_CABLE:\t\t\ten=1 v=12000 p=0\nFCC: VOTER_LRP:\t\ten=1 v=8200 p=0\nFCC: OLD: en=0 v=100 p=0\nFCC: voter=VOTER_LRP type=Min v=8200"
            )
        assertEquals(2, votes.size)
        assertEquals(listOf(false, true), votes.map { it.winner })
    }

    @Test
    fun preservesNumericZeroAndEmptyPresenceFlagsAsDifferentTypes() {
        val p =
            PropertyParser.parse(
                "GCM_CATALOG/2\n0\n@gcm:battery,zero\n00 00 00 00\n@ok:4\n@gcm:battery,flag\n\n@ok:0\nGCM_END\n"
            )
        assertTrue(p.first { it.key.endsWith("flag") }.presence)
        assertEquals(listOf(0L), p.first { it.key.endsWith("zero") }.numbers())
    }

    @Test
    fun readsBigEndianAndNeverExecutesPropertyContent() {
        val p = Property("value", byteArrayOf(-1, -1, -1, -50))
        assertEquals(listOf(4294967246L), p.numbers())
        val str = Property("battery,vendor", "x;reboot\u0000".toByteArray())
        assertEquals(listOf("x;reboot"), str.strings())
        assertEquals(
            listOf(536870912L),
            Property("battery,bitmask", byteArrayOf(32, 0, 0, 0)).numbers(),
        )
    }

    @Test
    fun usesTheLiveTableAndScreenSpecificRecoveryValues() {
        val v = listOf(412, 402, 398, 388, 398, 388, 378, 368, 360, 360, 2050, 8200, 550, 2200, 800)
        val bytes =
            v.flatMap { x ->
                    listOf(
                        (x ushr 24).toByte(),
                        (x ushr 16).toByte(),
                        (x ushr 8).toByte(),
                        x.toByte(),
                    )
                }
                .toByteArray()
        val p = Property("battery,temp_table_LRP_60W_V2", bytes)
        assertEquals(37.8, LrpThresholds.from(p, true)!!.first, 0.001)
        assertEquals(38.8, LrpThresholds.from(p, false)!!.firstRecovery, 0.001)
        assertNull(LrpThresholds.from(Property("bad", byteArrayOf(0, 0, 0, 1)), true))
    }

    @Test
    fun retainsDefaultEffectiveVotesEvenWithoutAnActiveNamedVote() {
        val r =
            VoteParser.results(
                "MAX_APDO_VOLT: INIT: v=20000\nMAX_APDO_VOLT: voter=None type=Min v=20000\nMPP_PLIM: voter=None type=Min v=-22"
            )
        assertEquals(2, r.size)
        assertEquals(20000L, r[0].value)
        assertEquals(-22L, r[1].value)
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsIncompleteRootFrames() {
        Frames.snapshot("GCM_SNAPSHOT/1\n0\n@gcm:capacity\n40")
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsNonRootResponse() {
        Frames.snapshot("GCM_SNAPSHOT/1\n2000\nGCM_END")
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsMalformedCatalogHex() {
        PropertyParser.parse("GCM_CATALOG/2\n0\n@gcm:bad\nreboot\n@ok:1\nGCM_END")
    }

    @Test
    fun commandsOnlyReadFixedPathsAndNeverContainSettingsWrites() {
        for (c in listOf(ReadCommands.snapshot, ReadCommands.catalog)) {
            for (bad in
                listOf(
                    "setprop",
                    "settings put",
                    "tee ",
                    "chmod",
                    "chown",
                    "reboot",
                    "kill ",
                    "input ",
                    "dmesg",
                    "logcat",
                )) assertFalse(bad, c.contains(bad))
            assertFalse(Regex("(?<![0-9])>(?!/dev/null)").containsMatchIn(c))
        }
        assertTrue(ReadCommands.fields.size >= 40)
        assertTrue(ReadCommands.fields.all { it.matches(Regex("[a-z0-9_]+")) })
    }

    @Test
    fun matchesOnlyEnabledVotesWithTheSameGroupSourceAndNonnegativeValue() {
        for (result in listOf(
            "FCC: voter=SOURCE type=Min v=2100",
            "FCC: voter=OTHER type=Min v=2000",
            "ICL: voter=SOURCE type=Min v=2000",
            "FCC: voter=SOURCE type=Min v=-22",
            "FCC: voter=SOURCE type=Min v=2000\nFCC: voter=OTHER type=Min v=2100",
        )) {
            val raw = "FCC: SOURCE: en=1 v=2000\nFCC: SOURCE: en=1 v=-22\n$result"
            val snapshot = Snapshot(1, mapOf("status" to "Charging", "voter_status" to raw), true)
            val assessment = ChargeAssessment.from(snapshot, emptyList())
            assertTrue(result, snapshot.votes().none { it.winner })
            assertTrue(result, assessment.controls.none { it.selected })
            assertNull(snapshot.selectedVote("FCC"))
        }
        val raw = "FCC: voter=SOURCE type=Min v=0\nFCC: SOURCE: en=1 v=0\nICL: OTHER: en=0 v=0"
        assertTrue(VoteParser.parse(raw).single().winner)
    }

    @Test
    fun snapshotSharesTheReportButACopyWithNewFieldsHasItsOwnReport() {
        val raw = "FCC: SOURCE: en=1 v=0\nFCC: voter=SOURCE type=Min v=0"
        val snapshot = Snapshot(1, mapOf("status" to "Charging", "voter_status" to raw), true)
        val assessment = ChargeAssessment.from(snapshot, emptyList())
        assertSame(snapshot.votes(), snapshot.votes())
        assertSame(snapshot.voteResults(), snapshot.voteResults())
        assertSame(snapshot.selectedVote("FCC"), assessment.controls.single().vote)
        assertTrue(assessment.controls.single().selected)
        assertTrue(snapshot.copy(fields = emptyMap()).votes().isEmpty())
    }

    @Test
    fun hexRoundTripsAllBytesAndPreservesLeadingZerosAndUnsignedValues() {
        val bytes = ByteArray(256) { it.toByte() }
        val text = Property("key", bytes).hex()
        assertEquals(256 * 3 - 1, text.length)
        assertTrue(text.startsWith("00 01 02 03 04"))
        assertTrue(text.endsWith("fa fb fc fd fe ff"))
        assertArrayEquals(bytes, PropertyParser.decodeHex(text.uppercase()))
        assertArrayEquals(byteArrayOf(0, 10, -1), PropertyParser.decodeHex(" 00\t0A\r\nfF "))
        assertEquals("", Property("flag", byteArrayOf()).hex())
        assertEquals("00 01 ff", Property("raw", byteArrayOf(0, 1, -1)).display())
        assertEquals("4294967295", Property("value", byteArrayOf(-1, -1, -1, -1)).display())
        assertEquals("a · b", Property("name", "a\u0000b\u0000".toByteArray()).display())
    }

    @Test
    fun rejectsOddHexInvalidDigitsAndJoinedBytes() {
        for (hex in listOf("0", "0 1", "0x", "-1", "💡", "0123", "00 01g", "AA FF 1", "g0")) {
            assertThrows(hex, IllegalArgumentException::class.java) { PropertyParser.decodeHex(hex) }
        }
    }

    private fun catalogFrame(value: String) =
        "GCM_CATALOG/2\n0\n@gcm:battery,first\n00\n@ok:1\n@gcm:battery,second\n$value\nGCM_END\n"

    @Test
    fun acceptsOnlyExplicitlySuccessfulEmptyPropertiesAndRejectsPartialTables() {
        assertTrue(PropertyParser.parse(catalogFrame("@ok:0")).last().presence)
        for (value in listOf(
            "", "@error", "01\n@error", "@overflow", "aa\n@overflow", "@ok:1",
            "00\n@ok:0", "00\n@ok:2", "00 01", "@ok:-1", "00\n@ok:1\n@ok:1",
        )) {
            assertThrows(value, IllegalArgumentException::class.java) { PropertyParser.parse(catalogFrame(value)) }
        }
        assertThrows(IllegalArgumentException::class.java) {
            PropertyParser.parse("GCM_CATALOG/1\n0\n@gcm:old\n\nGCM_END\n")
        }
    }

    @Test
    fun acceptsExactlySixteenKiBAndRejectsAnyExtraByteOrTruncatedOutput() {
        val hex = "aa ".repeat(16 * 1024)
        val maximum = PropertyParser.parse(catalogFrame("$hex\n@ok:16384")).last()
        assertEquals(16 * 1024, maximum.bytes.size)
        assertEquals(hex.trimEnd(), maximum.hex())
        for (value in listOf("$hex\n@ok:16385", "${hex}bb\n@ok:16384", "${hex}bb\n@ok:16385")) {
            assertThrows(IllegalArgumentException::class.java) { PropertyParser.parse(catalogFrame(value)) }
        }
        assertTrue(ReadCommands.catalog.contains("-N 16385"))
        assertFalse(ReadCommands.catalog.contains("| od"))
    }

    @Test
    fun refreshedSettingsCompareRawBytesAndLocalizedDetails() {
        val description = SettingDescription("電池名", "電池", "文字列", "")
        fun row(text: String, details: SettingDescription = description) =
            SettingRow(Property("battery,vendor", text.toByteArray()), details)
        val first = row("Battery\u0000")
        assertTrue(first.hasSameContent(row("Battery\u0000")))
        val padded = row("Battery\u0000\u0000")
        assertEquals(first.display, padded.display)
        assertFalse(first.hasSameContent(padded))
        assertFalse(first.hasSameContent(row("Battery\u0000", description.copy(note = "製造元"))))
    }

    @Test
    fun searchesDescriptionsUnitsEnglishTitlesKeysAndDisplayedValues() {
        val description = SettingDescription("上限電流", "段階充電", "mA", "画面消灯時")
        val row = SettingRow(Property("battery,charge_limit", byteArrayOf(0, 0, 1, 0)), description)
        for (query in listOf("上限電流", "段階充電", "mA", "画面消灯時", "Charge Limit", "battery,charge_limit", "256")) {
            assertTrue(query, query.lowercase() in row.searchText)
        }
    }
}
