package com.example.hardwareassistant.hardware;

import java.io.IOException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import com.example.hardwareassistant.hardware.HardwareInfo.*;
import com.example.hardwareassistant.hardware.ToolResult.Status;

public class HardwareInfoService {

    private final CommandRunner commandRunner;
    private final Path root; // "/" in production, a temp directory in tests

    public HardwareInfoService(CommandRunner commandRunner, Path root) {
        this.commandRunner = commandRunner;
        this.root = root;
    }

    public ToolResult<Cpu> cpu() {
        return commandRunner.run(SystemCommand.LSCPU).map(CommandOutputParser::cpu);
    }

    public ToolResult<Memory> memory() {
        return file("proc/meminfo").map(CommandOutputParser::memory);
    }

    public ToolResult<MemorySlots> memorySlots() {
        return commandRunner.run(SystemCommand.DMI_MEMORY).map(CommandOutputParser::memorySlots);
    }

    public ToolResult<List<Disk>> disks() {
        return commandRunner.run(SystemCommand.LSBLK).map(CommandOutputParser::disks);
    }

    public ToolResult<List<Gpu>> gpus() {
        return commandRunner.run(SystemCommand.LSPCI).map(CommandOutputParser::gpus);
    }

    public ToolResult<List<Battery>> batteries() {
        List<Battery> found = new ArrayList<>();
        Path supplies = root.resolve("sys/class/power_supply");
        try (DirectoryStream<Path> dirs = Files.newDirectoryStream(supplies, "BAT*")) {
            for (Path batteryDir : dirs) {
                Long full = number(batteryDir, "energy_full", "charge_full");
                Long design = number(batteryDir, "energy_full_design", "charge_full_design");
                Long charge = number(batteryDir, "capacity");
                Integer health = full == null || design == null || design == 0
                        ? null : (int) Math.round(100.0 * full / design);
                found.add(new Battery(batteryDir.getFileName().toString(),
                        charge == null ? null : charge.intValue(), health));
            }
        } catch (IOException e) {
            return ToolResult.fail(Status.UNAVAILABLE, "No power supply information");
        }
        return found.isEmpty()
                ? ToolResult.fail(Status.UNAVAILABLE, "No battery was reported")
                : ToolResult.ok(found);
    }

    public ToolResult<SystemInfo> system() {
        String os = file("etc/os-release").map(text -> text.lines()
                .filter(l -> l.startsWith("PRETTY_NAME="))
                .map(l -> l.substring("PRETTY_NAME=".length()).replace("\"", ""))
                .findFirst().orElse(null)).data();
        return ToolResult.ok(new SystemInfo(
                text("sys/class/dmi/id/sys_vendor"),
                text("sys/class/dmi/id/product_name"),
                os,
                text("proc/sys/kernel/osrelease")));
    }

    private ToolResult<String> file(String relative) {
        try {
            return ToolResult.ok(Files.readString(root.resolve(relative)));
        } catch (IOException e) {
            return ToolResult.fail(Status.UNAVAILABLE, "Cannot read /" + relative);
        }
    }

    private String text(String relative) {
        String value = file(relative).data();
        return value == null ? null : value.strip();
    }

    private Long number(Path dir, String... names) {
        for (String name : names) {
            try {
                return Long.parseLong(Files.readString(dir.resolve(name)).strip());
            } catch (IOException | NumberFormatException ignored) {
                // try the next name: drivers expose different files
            }
        }
        return null;
    }
}
