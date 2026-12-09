package dev.tsumiki.mcp.adapter;

import static java.nio.charset.StandardCharsets.UTF_8;

import dev.tsumiki.common.Actor;
import dev.tsumiki.mcp.Arguments;
import dev.tsumiki.mcp.McpParam;
import dev.tsumiki.mcp.McpTool;
import dev.tsumiki.mcp.TsumikiTools;
import dev.tsumiki.project.ProjectService;
import dev.tsumiki.sprint.SprintService;
import dev.tsumiki.ticket.CommentService;
import dev.tsumiki.ticket.TicketService;
import dev.tsumiki.user.UserService;
import io.modelcontextprotocol.common.McpTransportContext;
import io.modelcontextprotocol.server.McpServer;
import io.modelcontextprotocol.server.McpStatelessServerFeatures.SyncToolSpecification;
import io.modelcontextprotocol.server.McpStatelessSyncServer;
import io.modelcontextprotocol.server.transport.HttpServletStatelessServerTransport;
import io.modelcontextprotocol.spec.McpSchema;
import io.modelcontextprotocol.spec.McpSchema.CallToolResult;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Validator;
import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBooleanProperty;
import org.springframework.boot.web.servlet.ServletRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.Resource;
import org.springframework.security.core.Authentication;
import tools.jackson.databind.json.JsonMapper;

/**
 * Wires the tools of {@link TsumikiTools} into the MCP Java SDK: a stateless Streamable HTTP
 * servlet at {@code /mcp}. The security filter chain authenticates every request (bearer token),
 * the authenticated {@link Actor} travels to the tools in the transport context. The agent workflow
 * in {@code mcp/instructions.md} is sent to clients as server instructions. The only place that uses
 * the SDK; switched off with {@code tsumiki.mcp.enabled=false}.
 */
@Configuration
@ConditionalOnBooleanProperty(name = "tsumiki.mcp.enabled", matchIfMissing = true)
class McpServerConfig {

    private static final String ENDPOINT = "/mcp";
    private static final String ACTOR = "actor";

    @Bean
    TsumikiTools tsumikiTools(ProjectService projectService, TicketService ticketService,
            CommentService commentService, SprintService sprintService, UserService userService, Validator validator) {
        return new TsumikiTools(projectService, ticketService, commentService, sprintService, userService, validator);
    }

    @Bean
    HttpServletStatelessServerTransport mcpTransport() {
        return HttpServletStatelessServerTransport.builder()
                .messageEndpoint(ENDPOINT)
                .contextExtractor(McpServerConfig::actorContext)
                .build();
    }

    @Bean
    ServletRegistrationBean<HttpServletStatelessServerTransport> mcpServlet(HttpServletStatelessServerTransport transport) {
        ServletRegistrationBean<HttpServletStatelessServerTransport> registration =
                new ServletRegistrationBean<>(transport, ENDPOINT);
        registration.setAsyncSupported(true);
        return registration;
    }

    @Bean
    McpStatelessSyncServer mcpServer(HttpServletStatelessServerTransport transport, TsumikiTools tools,
            JsonMapper jsonMapper, @Value("classpath:mcp/instructions.md") Resource instructions) throws IOException {
        return McpServer.sync(transport)
                .serverInfo("tsumiki", "1.0")
                .instructions(instructions.getContentAsString(UTF_8))
                .capabilities(McpSchema.ServerCapabilities.builder().tools(false).build())
                .tools(tools.tools().stream().map(tool -> specification(tool, jsonMapper)).toList())
                .build();
    }

    /** The security filter chain has authenticated the request, so its principal is the actor. */
    private static McpTransportContext actorContext(HttpServletRequest request) {
        if (request.getUserPrincipal() instanceof Authentication authentication
                && authentication.getPrincipal() instanceof Actor actor) {
            return McpTransportContext.create(Map.of(ACTOR, actor));
        }
        return McpTransportContext.EMPTY;
    }

    private static SyncToolSpecification specification(McpTool tool, JsonMapper jsonMapper) {
        McpSchema.Tool definition = McpSchema.Tool.builder()
                .name(tool.name())
                .description(tool.description())
                .inputSchema(inputSchema(tool.params()))
                .build();
        return SyncToolSpecification.builder()
                .tool(definition)
                .callHandler((context, request) -> call(tool, context, request, jsonMapper))
                .build();
    }

    private static CallToolResult call(McpTool tool, McpTransportContext context, McpSchema.CallToolRequest request,
            JsonMapper jsonMapper) {
        if (!(context.get(ACTOR) instanceof Actor actor)) {
            throw new IllegalStateException("MCP request without authenticated actor");
        }
        try {
            Object result = tool.handler().call(actor, new Arguments(request.arguments()));
            String text = result instanceof String message ? message : jsonMapper.writeValueAsString(result);
            return CallToolResult.builder().addTextContent(text).build();
        } catch (RuntimeException e) {
            String message = TsumikiTools.errorMessage(e).orElseThrow(() -> e);
            return CallToolResult.builder().addTextContent(message).isError(true).build();
        }
    }

    private static Map<String, Object> inputSchema(List<McpParam> params) {
        Map<String, Object> properties = new LinkedHashMap<>();
        for (McpParam param : params) {
            properties.put(param.name(), propertySchema(param));
        }
        return Map.of(
                "type", "object",
                "properties", properties,
                "required", params.stream().filter(McpParam::required).map(McpParam::name).toList());
    }

    private static Map<String, Object> propertySchema(McpParam param) {
        Map<String, Object> values = param.values().isEmpty() ? Map.of() : Map.of("enum", param.values());
        Map<String, Object> schema = new LinkedHashMap<>();
        switch (param.type()) {
            case STRING -> {
                schema.put("type", "string");
                schema.putAll(values);
            }
            case INTEGER -> schema.put("type", "integer");
            case STRING_LIST -> {
                schema.put("type", "array");
                Map<String, Object> items = new LinkedHashMap<>(Map.of("type", "string"));
                items.putAll(values);
                schema.put("items", items);
            }
        }
        schema.put("description", param.description());
        return schema;
    }
}
