package dev.tsumiki.mcp;

import dev.tsumiki.common.Actor;
import java.util.List;

/**
 * A tool, independent of the MCP SDK. The handler returns a view (serialized as JSON) or a plain
 * text message and signals errors with the exceptions from {@code common}.
 */
public record McpTool(String name, String description, List<McpParam> params, Handler handler) {

    @FunctionalInterface
    public interface Handler {

        Object call(Actor actor, Arguments arguments);
    }
}
