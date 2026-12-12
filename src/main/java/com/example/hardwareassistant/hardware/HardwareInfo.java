package com.example.hardwareassistant.hardware;

import java.util.List;

/** Normalised data. Only these fields reach the model, so serial numbers never do. */
public final class HardwareInfo {
    private HardwareInfo() {}

    public record Cpu(String model, String architecture, Integer logicalCpus,
                      Integer physicalCores, Integer sockets, String hypervisor) {}

    public record Memory(double usableGiB, double availableGiB) {}

    public record MemoryModule(String slot, double sizeGiB, String type, String formFactor, String speed) {}

    public record MemorySlots(int totalSlots, int usedSlots, int freeSlots, double installedGiB,
                              Double boardMaxGiB, Double additionalGiB, Double estimatedMaxPerSlotGiB,
                              boolean possiblySoldered, List<MemoryModule> modules) {}

    public record Disk(String name, String model, double sizeGB, String transport, String kind) {}

    public record Gpu(String vendor, String model) {}

    public record Battery(String name, Integer chargePercent, Integer healthPercent) {}

    public record SystemInfo(String vendor, String product, String os, String kernel) {}
}
