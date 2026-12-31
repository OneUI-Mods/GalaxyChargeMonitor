package dev.ryuya.galaxycharge

import java.io.File
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class ReadCommandsTest {
    @get:Rule val folder = TemporaryFolder()

    private fun file(path: String, value: String) {
        val target = File(folder.root, path)
        target.parentFile?.mkdirs()
        target.writeText(value)
    }

    private fun supply(name: String, type: String, level: Int) {
        val path = "sys/class/power_supply/$name"
        file("$path/type", "$type\n")
        file("$path/status", "Charging\n")
        file("$path/capacity", "$level\n")
    }

    // ルート権限を使わず、一時ディレクトリ内のファイルだけで実際の読み取り処理を試す。
    private fun runScript(command: String): String {
        assumeTrue(File("/bin/sh").canExecute())
        val script = command.replace("/sys/", "./sys/").replace("/proc/", "./proc/")
            .replace("id -u", "printf '0\\n'")
        // macOS の stat ではファイルサイズの指定方法が異なる。
        val stat = if (System.getProperty("os.name").orEmpty().startsWith("Mac")) {
            "stat() { command stat -f %z \"\$3\"; }\n"
        } else ""
        val process = ProcessBuilder("/bin/sh", "-c", stat + script)
            .directory(folder.root).redirectErrorStream(true).start()
        val output = process.inputStream.bufferedReader().use { it.readText() }
        assertEquals(output, 0, process.waitFor())
        return output
    }

    private fun snapshot() = Frames.snapshot(runScript(ReadCommands.snapshot))

    private fun catalog() = PropertyParser.parse(runScript(ReadCommands.catalog))

    @Test
    fun prefersTheSystemBatteryAndNeverMixesFieldsAcrossSupplies() {
        supply("battery", "Battery", 72)
        supply("sub", "Battery", 34)
        supply("usb", "USB", 5)
        file("sys/class/power_supply/sub/current_now", "1700000")
        file("sys/class/power_supply/usb/voltage_now", "9000000")
        file("sys/class/power_supply/battery/batt_current_ua_now", "-200000")
        val result = snapshot()
        assertEquals("72", result.text("capacity"))
        assertEquals(-200000.0, result.currentMicroamps!!, 0.0)
        assertNull(result.text("current_now"))
        assertNull(result.voltageMicrovolts)
    }

    @Test
    fun partialBatteryReadKeepsAvailableDataAndDoesNotSubstituteUsbValues() {
        file("sys/class/power_supply/battery/batt_temp", "283\n")
        supply("usb", "USB", 96)
        val result = snapshot()
        assertEquals(28.3, result.temperature("temp")!!, 0.0)
        assertNull(result.capacityPercent)
        assertNull(result.status)
        assertEquals(ReadCommands.fields.toSet() + "clock", result.fields.keys)
    }

    @Test
    fun alternateSupplyMustBeUniquePresentAndNotAPeripheral() {
        supply("battery", "USB", 80)
        supply("stylus", "Battery", 40)
        file("sys/class/power_supply/stylus/scope", "Device\n")
        supply("unused", "Battery", 10)
        file("sys/class/power_supply/unused/present", "0\n")
        supply("sec-battery", "Battery", 33)
        assertEquals("33", snapshot().text("capacity"))
        supply("other", "Battery", 66)
        val ambiguous = snapshot()
        assertNull(ambiguous.text("capacity"))
        assertNull(ambiguous.status)
    }

    @Test
    fun boundNodeTakesPriorityOverOtherDeviceTreePaths() {
        supply("sec-battery", "Battery", 24)
        val path = "sys/class/power_supply/sec-battery/device/of_node"
        file("$path/battery,flag", "")
        file("$path/battery,wire_normal_warm_thresh", "\u0000\u0000\u0001\u007f")
        file("sys/firmware/devicetree/base/samsung_mobile_device/battery/battery,other", "")
        val properties = catalog()
        assertEquals(listOf("battery,flag", "battery,wire_normal_warm_thresh"), properties.map { it.key })
        assertTrue(properties.first().presence)
        assertEquals(listOf(383L), properties.last().numbers())
    }

    @Test
    fun skipsUnrelatedAndDisabledNodesAndReadsOnlyOneCatalog() {
        val base = "sys/firmware/devicetree/base"
        file("$base/samsung_mobile_device/battery/compatible", "simple-battery\u0000")
        file("$base/battery/status", "disabled\u0000")
        file("$base/battery/battery,unused", "")
        file("$base/soc/battery@0/status", "okay\u0000")
        file("$base/soc/battery@0/battery,enabled", "")
        file("proc/device-tree/battery/battery,other", "")
        assertEquals(listOf("battery,enabled", "status"), catalog().map { it.key })
    }

    @Test
    fun acceptsTheOriginalLayoutAndTheDeviceTreeAliasIndependently() {
        assertThrows(IllegalArgumentException::class.java) { catalog() }
        file("proc/device-tree/battery/battery,alternate", "")
        assertEquals("battery,alternate", catalog().single().key)
        file("sys/firmware/devicetree/base/samsung_mobile_device/battery/battery,original", "")
        assertEquals("battery,original", catalog().single().key)
    }
}
