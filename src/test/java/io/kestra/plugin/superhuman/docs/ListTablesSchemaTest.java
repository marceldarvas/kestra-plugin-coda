// ABOUTME: Checks the ListTables property schema Kestra generates for its editor and plugin docs.
// ABOUTME: Guards that user-facing properties appear and the test-only baseUrl does not.
package io.kestra.plugin.superhuman.docs;

import io.kestra.core.docs.JsonSchemaGenerator;
import io.kestra.core.junit.annotations.KestraTest;
import io.kestra.core.models.tasks.Task;
import jakarta.inject.Inject;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.*;

@KestraTest
class ListTablesSchemaTest {
    @Inject
    private JsonSchemaGenerator jsonSchemaGenerator;

    @Test
    @SuppressWarnings("unchecked")
    void schemaShowsUserPropertiesButNotBaseUrl() {
        Map<String, Object> schema = jsonSchemaGenerator.properties(Task.class, ListTables.class);
        Map<String, Object> properties = (Map<String, Object>) schema.get("properties");

        assertThat(properties, hasKey("apiToken"));
        assertThat(properties, hasKey("docId"));
        assertThat(properties, not(hasKey("baseUrl")));
    }
}
