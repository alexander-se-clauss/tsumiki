package dev.tsumiki.web;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.Operation;
import io.swagger.v3.oas.models.PathItem;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.media.MapSchema;
import io.swagger.v3.oas.models.media.Schema;
import io.swagger.v3.oas.models.media.StringSchema;
import io.swagger.v3.oas.models.responses.ApiResponse;
import io.swagger.v3.oas.models.responses.ApiResponses;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import io.swagger.v3.oas.models.servers.Server;
import java.util.List;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** The OpenAPI document at /v3/api-docs, committed as docs/spec/openapi.json. */
@Configuration
class OpenApiConfig {

    private static final String BEARER = "bearerToken";
    private static final String SESSION = "sessionCookie";

    @Bean
    OpenAPI openApi() {
        return new OpenAPI()
                .info(new Info().title("Tsumiki API").version("1").description("""
                        Humans use the session cookie (plus the `X-XSRF-TOKEN` header on mutating requests), \
                        agents use `Authorization: Bearer tsk_...`. \
                        PATCH is a partial update: an absent field stays unchanged, `null` clears it where clearing is allowed. \
                        Errors are problem details (`application/problem+json`)."""))
                // fixed, so the document does not depend on the host it was fetched from
                .servers(List.of(new Server().url("/")))
                .components(new Components()
                        .addSecuritySchemes(BEARER, new SecurityScheme().type(SecurityScheme.Type.HTTP).scheme("bearer")
                                .description("API token `tsk_...`"))
                        .addSecuritySchemes(SESSION, new SecurityScheme().type(SecurityScheme.Type.APIKEY)
                                .in(SecurityScheme.In.COOKIE).name("JSESSIONID")))
                .addSecurityItem(new SecurityRequirement().addList(BEARER))
                .addSecurityItem(new SecurityRequirement().addList(SESSION));
    }

    /**
     * Views always contain every field ({@code null} where empty), so all their properties are
     * required. Request bodies ({@code ...Command}, {@code ...Request}) keep the required fields
     * derived from their validation annotations.
     */
    @Bean
    OpenApiCustomizer viewPropertiesRequired() {
        return api -> api.getComponents().getSchemas().forEach((name, schema) -> {
            if (!name.endsWith("Command") && !name.endsWith("Request") && !name.equals("ProblemDetail")
                    && schema.getProperties() != null) {
                schema.setRequired(List.copyOf(schema.getProperties().keySet()));
            }
        });
    }

    /** OpenAPI 3.1 requires both type and enum to allow null. */
    @Bean
    OpenApiCustomizer nullableEnums() {
        return api -> {
            for (Schema<?> schema : api.getComponents().getSchemas().values()) {
                if (schema.getProperties() == null) {
                    continue;
                }
                for (Schema<?> property : schema.getProperties().values()) {
                    if (property.getEnum() != null && property.getTypes() != null
                            && property.getTypes().contains("null") && !property.getEnum().contains(null)) {
                        property.addEnumItemObject(null);
                    }
                }
            }
        };
    }

    /** Spring writes the extra problem properties as top-level fields; ours is the {@code errors} map. */
    @Bean
    OpenApiCustomizer problemDetailErrors() {
        return api -> {
            Schema<?> problem = api.getComponents().getSchemas().get("ProblemDetail");
            problem.getProperties().remove("properties");
            problem.addProperty("errors", new MapSchema().additionalProperties(new StringSchema())
                    .description("Validation errors: message by field"));
        };
    }

    /** Logout is handled by Spring Security, not by a controller, so springdoc does not see it. */
    @Bean
    OpenApiCustomizer logoutEndpoint() {
        return api -> api.getPaths().addPathItem("/api/auth/logout", new PathItem().post(new Operation()
                .addTagsItem("auth-controller")
                .operationId("logout")
                .summary("Ends the session")
                .responses(new ApiResponses().addApiResponse("204", new ApiResponse().description("No Content")))));
    }
}
