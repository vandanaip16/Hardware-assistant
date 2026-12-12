package com.example.hardwareassistant.hardware;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;

import com.example.hardwareassistant.hardware.ToolResult.Status;

/** Runs allow-listed commands: no shell, fixed directories, timeout, output cap. */
public class ProcessCommandRunner implements CommandRunner {

    private static final List<String> DIRS = List.of("/usr/bin", "/usr/sbin", "/bin", "/sbin");
    private static final int MAX_BYTES = 64 * 1024;
    private static final int TIMEOUT_SECONDS = 5;

    @Override
    public ToolResult<String> run(SystemCommand command) {
        Optional<String> binary = find(command.binary);
        if (binary.isEmpty()) {
            return ToolResult.fail(Status.TOOL_MISSING, command.binary + " is not installed");
        }
        List<String> arguments = new ArrayList<>();
        boolean viaSudo = command.needsRoot && !"root".equals(System.getProperty("user.name"));
        if (viaSudo) {
            Optional<String> sudo = find("sudo");
            if (sudo.isEmpty()) return needsRoot(command);
            arguments.add(sudo.get());
            arguments.add("-n"); // never prompt for a password
        }
        arguments.add(binary.get());
        arguments.addAll(command.args);
        return execute(command, arguments, viaSudo);
    }

    private ToolResult<String> execute(SystemCommand command, List<String> arguments, boolean viaSudo) {
        Path outputFile = null;
        Path errorFile = null;
        try {
            outputFile = Files.createTempFile("hardware-assistant", ".out");
            errorFile = Files.createTempFile("hardware-assistant", ".err");
            ProcessBuilder processBuilder = new ProcessBuilder(arguments)
                    .redirectOutput(outputFile.toFile())
                    .redirectError(errorFile.toFile());
            processBuilder.environment().clear();
            processBuilder.environment().put("LC_ALL", "C"); // stable, English output to parse
            Process process = processBuilder.start();
            if (!process.waitFor(TIMEOUT_SECONDS, TimeUnit.SECONDS)) {
                process.destroyForcibly();
                return ToolResult.fail(Status.UNAVAILABLE, command.binary + " timed out");
            }
            if (process.exitValue() != 0) {
                String error = read(errorFile).toLowerCase();
                if (command.needsRoot && (viaSudo || error.contains("permission denied"))) {
                    return needsRoot(command);
                }
                return ToolResult.fail(Status.UNAVAILABLE,
                        command.binary + " failed with exit code " + process.exitValue());
            }
            return ToolResult.ok(read(outputFile));
        } catch (IOException e) {
            return ToolResult.fail(Status.UNAVAILABLE, "Could not run " + command.binary);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return ToolResult.fail(Status.UNAVAILABLE, "Interrupted");
        } finally {
            delete(outputFile);
            delete(errorFile);
        }
    }

    private static ToolResult<String> needsRoot(SystemCommand command) {
        return ToolResult.fail(Status.NEEDS_ROOT,
                command.binary + " needs root. See 'Root access' in the README to allow this one command.");
    }

    private static Optional<String> find(String name) {
        return Stream.of(DIRS.toArray(String[]::new))
                .map(dir -> Path.of(dir, name))
                .filter(Files::isExecutable)
                .map(Path::toString)
                .findFirst();
    }

    private static String read(Path file) throws IOException {
        try (InputStream stream = Files.newInputStream(file)) {
            return new String(stream.readNBytes(MAX_BYTES), StandardCharsets.UTF_8);
        }
    }

    private static void delete(Path file) {
        if (file != null) file.toFile().delete();
    }
}
