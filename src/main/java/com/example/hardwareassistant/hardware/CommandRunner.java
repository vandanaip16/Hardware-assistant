package com.example.hardwareassistant.hardware;

public interface CommandRunner {
    ToolResult<String> run(SystemCommand command);
}
