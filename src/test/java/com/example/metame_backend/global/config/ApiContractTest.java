package com.example.metame_backend.global.config;

import com.example.metame_backend.domain.report.domain.ReportType;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class ApiContractTest {
    private JsonNode spec() throws Exception {
        return new ObjectMapper().readTree(Path.of("sources/Metame_api명세서.json").toFile());
    }

    @Test
    void reportFilterAndPayloadUseTheSameImplementedTypes() throws Exception {
        JsonNode doc = spec();
        JsonNode parameters = doc.path("paths").path("/v1/reports").path("get").path("parameters");
        JsonNode filter = null;
        for (JsonNode parameter : parameters) {
            if (parameter.path("name").asText().equals("report_type")) filter = parameter;
        }
        assertThat(filter).isNotNull();
        List<String> actual = new ArrayList<>();
        filter.path("schema").path("enum").forEach(value -> actual.add(value.asText()));
        assertThat(actual).containsExactlyElementsOf(Arrays.stream(ReportType.values()).map(Enum::name).toList());
        assertThat(actual).contains(filter.path("example").asText());
        for (String schema : List.of("Report", "GenerateReportRequest")) {
            JsonNode type = doc.path("components").path("schemas").path(schema).path("properties").path("report_type");
            assertThat(type.path("enum")).isEqualTo(filter.path("schema").path("enum"));
            assertThat(actual).contains(type.path("example").asText());
        }
    }

    @Test
    void counselingExamplesAndResponsesMatchTheWireContract() throws Exception {
        JsonNode doc = spec();
        JsonNode post = doc.path("paths").path("/v1/counseling-sessions/{sessionId}/messages").path("post");
        JsonNode example = post.path("requestBody").path("content").path("application/json").path("example");
        assertThat(example.has("branch_id")).isTrue();
        assertThat(post.path("responses").has("201")).isTrue();
        assertThat(post.path("responses").has("200")).isFalse();
        assertThat(doc.path("components").path("schemas").path("CreateMessageResponse")
                .path("properties").path("content").path("type").asText()).isEqualTo("string");
    }

    @Test
    void operationIdsAreUniqueAndLocalReferencesResolve() throws Exception {
        JsonNode doc = spec();
        Set<String> ids = new HashSet<>();
        for (JsonNode path : doc.path("paths")) {
            for (JsonNode operation : path) {
                if (operation.has("operationId")) {
                    String id = operation.path("operationId").asText();
                    assertThat(ids.add(id)).as("Duplicate operationId: %s", id).isTrue();
                }
            }
        }
        verifyReferences(doc, doc);
    }

    private void verifyReferences(JsonNode node, JsonNode doc) {
        if (node.has("$ref")) {
            String reference = node.path("$ref").asText();
            if (reference.startsWith("#/")) {
                assertThat(doc.at(reference.substring(1)).isMissingNode()).as(reference).isFalse();
            }
        }
        node.forEach(child -> verifyReferences(child, doc));
    }
}
