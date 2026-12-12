package com.example.hardwareassistant.hardware;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.example.hardwareassistant.hardware.HardwareInfo.*;

/** Pure functions from command output to records. Return null when data is absent. */
public final class CommandOutputParser {
    private CommandOutputParser() {}

    private static final Pattern PAIR = Pattern.compile("(\\w+)=\"([^\"]*)\"");
    private static final Pattern QUOTED = Pattern.compile("\"([^\"]*)\"");
    private static final Pattern SIZE = Pattern.compile("(\\d+)\\s*(kB|MB|GB|TB)");

    public static Cpu cpu(String lscpu) {
        Map<String, String> values = parseKeyValues(lscpu);
        if (!values.containsKey("Model name") && !values.containsKey("Architecture")) return null;
        Integer sockets = integer(values.get("Socket(s)"));
        Integer perSocket = integer(values.get("Core(s) per socket"));
        Integer cores = sockets == null || perSocket == null ? null : sockets * perSocket;
        return new Cpu(values.get("Model name"), values.get("Architecture"), integer(values.get("CPU(s)")),
                cores, sockets, values.get("Hypervisor vendor"));
    }

    public static Memory memory(String meminfo) {
        Map<String, String> values = parseKeyValues(meminfo);
        Double total = toGiB(values.get("MemTotal"));
        Double available = toGiB(values.get("MemAvailable"));
        return total == null || available == null ? null : new Memory(total, available);
    }

    public static MemorySlots memorySlots(String dmidecode) {
        List<MemoryModule> modules = new ArrayList<>();
        int slots = 0;
        double maxGiB = 0;
        boolean soldered = false;
        for (String block : dmidecode.split("\\R\\s*\\R")) {
            Map<String, String> values = parseKeyValues(block);
            if (block.contains("Physical Memory Array") && "System Memory".equals(values.get("Use"))) {
                Double max = toGiB(values.get("Maximum Capacity"));
                if (max != null) maxGiB += max;
            } else if (block.lines().anyMatch(l -> l.strip().equals("Memory Device"))) {
                slots++;
                String form = values.get("Form Factor");
                Double size = toGiB(values.get("Size"));
                if (size == null) continue; // empty slot
                if ("Row Of Chips".equalsIgnoreCase(form) || "Chip".equalsIgnoreCase(form)) soldered = true;
                modules.add(new MemoryModule(values.get("Locator"), size, values.get("Type"), form, values.get("Speed")));
            }
        }
        if (slots == 0) return null;

        double installed = round(modules.stream().mapToDouble(MemoryModule::sizeGiB).sum());
        Double max = maxGiB > 0 ? maxGiB : null;
        // All arithmetic happens here, so the model never has to do it.
        Double additional = max == null ? null : round(Math.max(0, max - installed));
        Double perSlot = max == null ? null : round(max / slots);
        return new MemorySlots(slots, modules.size(), slots - modules.size(), installed,
                max, additional, perSlot, soldered, List.copyOf(modules));
    }

    public static List<Disk> disks(String lsblk) {
        List<Disk> disks = new ArrayList<>();
        for (String line : lsblk.split("\\R")) {
            Map<String, String> values = new HashMap<>();
            Matcher matcher = PAIR.matcher(line);
            while (matcher.find()) values.put(matcher.group(1), matcher.group(2).strip());
            String name = values.getOrDefault("NAME", "");
            long bytes = Long.parseLong(values.getOrDefault("SIZE", "0"));
            if (!"disk".equals(values.get("TYPE")) || bytes == 0 || name.startsWith("zram")) continue;
            String transport = values.getOrDefault("TRAN", "");
            disks.add(new Disk(name, blankToNull(values.get("MODEL")), round(bytes / 1e9),
                    blankToNull(transport), diskKind(name, transport, values.get("ROTA"))));
        }
        return disks.isEmpty() ? null : disks;
    }

    private static String diskKind(String name, String transport, String rotational) {
        if ("nvme".equals(transport) || name.startsWith("nvme")) return "NVMe SSD";
        if ("virtio".equals(transport)) return "virtual disk";
        if (name.startsWith("mmcblk")) return "eMMC or SD card";
        if ("usb".equals(transport)) return "USB device, SSD or HDD unknown";
        if ("0".equals(rotational)) return "SSD";
        if ("1".equals(rotational)) return "HDD";
        return "unknown";
    }

    /** An empty list is a real answer here: lspci ran and found no display adapter. */
    public static List<Gpu> gpus(String lspci) {
        List<Gpu> gpus = new ArrayList<>();
        for (String line : lspci.split("\\R")) {
            List<String> quotedValues = new ArrayList<>();
            Matcher matcher = QUOTED.matcher(line);
            while (matcher.find()) quotedValues.add(matcher.group(1));
            if (quotedValues.size() < 3) continue;
            String type = quotedValues.get(0);
            if (type.contains("VGA") || type.contains("3D") || type.contains("Display")) {
                gpus.add(new Gpu(quotedValues.get(1), quotedValues.get(2)));
            }
        }
        return gpus;
    }

    /** "Key: value" lines, as printed by lscpu, dmidecode and /proc/meminfo. */
    private static Map<String, String> parseKeyValues(String text) {
        Map<String, String> map = new HashMap<>();
        for (String line : text.split("\\R")) {
            int colon = line.indexOf(':');
            if (colon > 0) {
                map.putIfAbsent(line.substring(0, colon).strip(), line.substring(colon + 1).strip());
            }
        }
        return map;
    }

    private static Double toGiB(String size) {
        if (size == null) return null;
        Matcher matcher = SIZE.matcher(size);
        if (!matcher.matches()) return null;
        double amount = Double.parseDouble(matcher.group(1));
        return round(switch (matcher.group(2)) {
            case "kB" -> amount / (1024 * 1024);
            case "MB" -> amount / 1024;
            case "TB" -> amount * 1024;
            default -> amount;
        });
    }

    private static Integer integer(String s) {
        return s != null && s.matches("\\d+") ? Integer.valueOf(s) : null;
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s;
    }

    static double round(double value) {
        return Math.round(value * 10) / 10.0;
    }
}
