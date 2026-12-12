package com.example.hardwareassistant;

import java.util.List;
import java.util.function.Supplier;

import org.springframework.ai.tool.annotation.Tool;

import com.example.hardwareassistant.hardware.HardwareInfo.*;
import com.example.hardwareassistant.hardware.HardwareInfoService;
import com.example.hardwareassistant.hardware.ToolResult;

/** The only things the model can do. No tool takes a parameter. */
public class HardwareTools {

    private final HardwareInfoService hardwareService;

    HardwareTools(HardwareInfoService hardwareService) {
        this.hardwareService = hardwareService;
    }

    @Tool(description = "CPU model, architecture, physical cores and logical CPUs")
    public ToolResult<Cpu> cpuInfo() {
        return runAndLog("cpu", hardwareService::cpu);
    }

    @Tool(description = "RAM usable by the OS and RAM currently available. Does not need root")
    public ToolResult<Memory> memoryUsage() {
        return runAndLog("memory usage", hardwareService::memory);
    }

    @Tool(description = "RAM slots used and free, installed modules and the board's maximum capacity. "
            + "Use for upgrade questions")
    public ToolResult<MemorySlots> memorySlots() {
        return runAndLog("memory slots", hardwareService::memorySlots);
    }

    @Tool(description = "Disks with model, size, transport and kind (NVMe SSD, SSD, HDD)")
    public ToolResult<List<Disk>> disks() {
        return runAndLog("disks", hardwareService::disks);
    }

    @Tool(description = "Graphics adapters: vendor and model. Does not report video memory")
    public ToolResult<List<Gpu>> gpus() {
        return runAndLog("GPUs", hardwareService::gpus);
    }

    @Tool(description = "Battery charge and health (full capacity compared with design capacity)")
    public ToolResult<List<Battery>> battery() {
        return runAndLog("battery", hardwareService::batteries);
    }

    @Tool(description = "Laptop vendor and product name, Linux distribution and kernel")
    public ToolResult<SystemInfo> systemInfo() {
        return runAndLog("system", hardwareService::system);
    }

    /** Shows the user what was actually inspected. No trace means the answer is unverified. */
    private <T> ToolResult<T> runAndLog(String label, Supplier<ToolResult<T>> call) {
        ToolResult<T> result = call.get();
        System.out.println("  [checked " + label + ": " + result.status() + "]");
        return result;
    }
}
