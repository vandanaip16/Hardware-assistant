package com.example.hardwareassistant.hardware;

import java.util.List;

/**
 * The complete allow-list. Every argument is a constant: nothing typed by the user
 * or produced by the model ever reaches a command line.
 */
public enum SystemCommand {
    LSCPU(false, "lscpu"),
    LSBLK(false, "lsblk", "-d", "-b", "-P", "-o", "NAME,MODEL,SIZE,TRAN,ROTA,TYPE"),
    LSPCI(false, "lspci", "-mm"),
    DMI_MEMORY(true, "dmidecode", "-t", "memory");

    final boolean needsRoot;
    final String binary;
    final List<String> args;

    SystemCommand(boolean needsRoot, String binary, String... args) {
        this.needsRoot = needsRoot;
        this.binary = binary;
        this.args = List.of(args);
    }
}
