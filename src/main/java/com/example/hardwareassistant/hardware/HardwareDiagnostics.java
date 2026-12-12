package com.example.hardwareassistant.hardware;

import java.nio.file.Path;

/** Prints what every tool returns on this machine. Needs no model and no libraries. */
public final class HardwareDiagnostics {
    public static void main(String[] args) {
        var hardwareService = new HardwareInfoService(new ProcessCommandRunner(), Path.of("/"));
        System.out.println("system       " + hardwareService.system());
        System.out.println("cpu          " + hardwareService.cpu());
        System.out.println("memory       " + hardwareService.memory());
        System.out.println("memorySlots  " + hardwareService.memorySlots());
        System.out.println("disks        " + hardwareService.disks());
        System.out.println("gpus         " + hardwareService.gpus());
        System.out.println("batteries    " + hardwareService.batteries());
    }
}
