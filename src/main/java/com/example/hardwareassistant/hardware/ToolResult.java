package com.example.hardwareassistant.hardware;

import java.util.function.Function;

/** What the model sees. A failure is data it can explain, not an exception. */
public record ToolResult<T>(Status status, T data, String note) {

    public enum Status { OK, NEEDS_ROOT, TOOL_MISSING, UNAVAILABLE }

    public static <T> ToolResult<T> ok(T data) {
        return new ToolResult<>(Status.OK, data, null);
    }

    public static <T> ToolResult<T> fail(Status status, String note) {
        return new ToolResult<>(status, null, note);
    }

    /** Parses successful output. Output we cannot understand becomes UNAVAILABLE. */
    public <R> ToolResult<R> map(Function<T, R> parser) {
        if (status != Status.OK) return fail(status, note);
        try {
            R parsed = parser.apply(data);
            return parsed == null
                    ? fail(Status.UNAVAILABLE, "The system did not report this information")
                    : ok(parsed);
        } catch (RuntimeException e) {
            return fail(Status.UNAVAILABLE, "Could not parse the system output");
        }
    }
}
