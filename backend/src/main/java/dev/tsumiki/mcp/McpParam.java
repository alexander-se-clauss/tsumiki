package dev.tsumiki.mcp;

import java.util.List;

/**
 * A tool parameter, independent of the MCP SDK. {@code values} lists the allowed values of an
 * enumeration (of the string or of each list element), empty for free text.
 */
public record McpParam(String name, Type type, boolean required, String description, List<String> values) {

    public enum Type {
        STRING,
        INTEGER,
        STRING_LIST
    }
}
