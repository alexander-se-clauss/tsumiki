package dev.tsumiki.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

/** Keeps the committed OpenAPI document in sync with the generated one. */
class OpenApiSnapshotTest extends ApiTestSupport {

    private static final Path SNAPSHOT = Path.of("../docs/spec/openapi.json");
    private static final String UPDATE = "openapi.update";

    @Test
    void generatedDocumentMatchesCommittedSnapshot() throws Exception {
        String generated = mvc.perform(get("/v3/api-docs")).andReturn().getResponse()
                .getContentAsString(StandardCharsets.UTF_8).strip() + "\n";
        if (Boolean.getBoolean(UPDATE)) {
            Files.writeString(SNAPSHOT, generated);
        }

        assertThat(Files.exists(SNAPSHOT) ? Files.readString(SNAPSHOT) : "")
                .as("docs/spec/openapi.json is outdated. Regenerate it with "
                        + "./backend/mvnw -f backend test -Dskip.frontend -Dtest=OpenApiSnapshotTest -D" + UPDATE + "=true")
                .isEqualTo(generated);
    }
}
