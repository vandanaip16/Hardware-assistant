package com.example.hardwareassistant.hardware;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;

import com.example.hardwareassistant.hardware.ToolResult.Status;

class HardwareInfoServiceTest {

    private static final String DMI = """
            Handle 0x0040, DMI type 16, 23 bytes
            Physical Memory Array
            \tUse: System Memory
            \tMaximum Capacity: 64 GB
            \tNumber Of Devices: 2

            Handle 0x0041, DMI type 17, 92 bytes
            Memory Device
            \tSize: 16 GB
            \tForm Factor: SODIMM
            \tLocator: DIMM A
            \tType: DDR4
            \tSpeed: 3200 MT/s
            \tSerial Number: SECRET123

            Handle 0x0042, DMI type 17, 92 bytes
            Memory Device
            \tSize: No Module Installed
            \tForm Factor: SODIMM
            \tLocator: DIMM B
            """;

    @Test
    void parsesTheExampleFromTheProblemStatement() {
        var slots = CommandOutputParser.memorySlots(DMI);
        assertEquals(2, slots.totalSlots());
        assertEquals(1, slots.usedSlots());
        assertEquals(16.0, slots.installedGiB());
        assertEquals(64.0, slots.boardMaxGiB());
        assertEquals(48.0, slots.additionalGiB());
        assertEquals(32.0, slots.estimatedMaxPerSlotGiB());
        assertTrue(!slots.toString().contains("SECRET123"));
    }

    @Test
    void flagsSolderedMemory() {
        assertTrue(CommandOutputParser.memorySlots(DMI.replaceFirst("SODIMM", "Row Of Chips")).possiblySoldered());
    }

    @Test
    void classifiesDisks() {
        var disks = CommandOutputParser.disks("""
                NAME="nvme0n1" MODEL="Samsung 980" SIZE="1000204886016" TRAN="nvme" ROTA="0" TYPE="disk"
                NAME="sda" MODEL="WD Blue" SIZE="2000398934016" TRAN="sata" ROTA="1" TYPE="disk"
                NAME="zram0" MODEL="" SIZE="8589934592" TRAN="" ROTA="0" TYPE="disk"
                """);
        assertEquals(2, disks.size());
        assertEquals("NVMe SSD", disks.get(0).kind());
        assertEquals("HDD", disks.get(1).kind());
    }

    @Test
    void picksOnlyDisplayAdapters() {
        var gpus = CommandOutputParser.gpus("""
                00:02.0 "VGA compatible controller" "Intel Corporation" "Iris Xe Graphics" -r0c "Dell" "x"
                00:14.0 "USB controller" "Intel Corporation" "USB 3.2" "Dell" "x"
                """);
        assertEquals(1, gpus.size());
        assertEquals("Iris Xe Graphics", gpus.get(0).model());
    }

    @Test
    void reportsFailuresInsteadOfGuessing() {
        var noRoot = new HardwareInfoService(command -> ToolResult.fail(Status.NEEDS_ROOT, "needs root"), Path.of("/"));
        assertEquals(Status.NEEDS_ROOT, noRoot.memorySlots().status());
        assertNull(noRoot.memorySlots().data());

        var garbage = new HardwareInfoService(command -> ToolResult.ok("nonsense"), Path.of("/"));
        assertEquals(Status.UNAVAILABLE, garbage.memorySlots().status());
        assertEquals(Status.UNAVAILABLE, garbage.cpu().status());
    }

    @Test
    void computesBatteryHealth() throws IOException {
        Path root = Files.createTempDirectory("hw");
        Path batteryDir = Files.createDirectories(root.resolve("sys/class/power_supply/BAT0"));
        Files.writeString(batteryDir.resolve("capacity"), "80\n");
        Files.writeString(batteryDir.resolve("charge_full"), "4000\n");
        Files.writeString(batteryDir.resolve("charge_full_design"), "5000\n");
        var battery = new HardwareInfoService(command -> null, root).batteries().data().get(0);
        assertEquals(80, battery.healthPercent());
        assertEquals(80, battery.chargePercent());
    }
}
