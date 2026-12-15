// ABOUTME: End-to-end test of ListTables against the real Superhuman Docs API.
// ABOUTME: Runs only when SUPERHUMAN_DOCS_API_TOKEN and SUPERHUMAN_DOCS_DOC_ID are set; the doc must hold a "Tasks" table.
package io.kestra.plugin.superhuman.docs;

import io.kestra.core.junit.annotations.KestraTest;
import io.kestra.core.models.property.Property;
import io.kestra.core.runners.RunContextFactory;
import io.kestra.plugin.superhuman.docs.models.Table;
import jakarta.inject.Inject;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

import java.util.Map;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.*;

@KestraTest
@EnabledIfEnvironmentVariable(named = "SUPERHUMAN_DOCS_API_TOKEN", matches = ".+")
@EnabledIfEnvironmentVariable(named = "SUPERHUMAN_DOCS_DOC_ID", matches = ".+")
class ListTablesLiveTest {
    @Inject
    private RunContextFactory runContextFactory;

    @Test
    void listsTablesOfARealDocument() throws Exception {
        ListTables task = ListTables.builder()
            .id("list")
            .type(ListTables.class.getName())
            .apiToken(Property.ofValue(System.getenv("SUPERHUMAN_DOCS_API_TOKEN")))
            .docId(Property.ofValue(System.getenv("SUPERHUMAN_DOCS_DOC_ID")))
            .build();

        ListTables.Output output = task.run(runContextFactory.of(Map.of()));

        // The test doc holds a "Tasks" table, so an empty list means the call or the parse went wrong.
        assertThat(output.getTables(), not(empty()));
        assertThat(output.getCount(), is(output.getTables().size()));
        for (Table table : output.getTables()) {
            assertThat(table.getId(), not(emptyOrNullString()));
            assertThat(table.getName(), not(emptyOrNullString()));
            assertThat(table.getType(), is("table"));
            assertThat(table.getTableType(), anyOf(is("table"), is("view"), is("database")));
            assertThat(table.getParent(), notNullValue());
            assertThat(table.getParent().getId(), not(emptyOrNullString()));
        }
        Table tasks = output.getTables().stream()
            .filter(table -> "Tasks".equals(table.getName()) && "table".equals(table.getTableType()))
            .findFirst()
            .orElseThrow(() -> new AssertionError("No table named Tasks in the test doc"));
        assertThat(tasks.getParent().getName(), not(emptyOrNullString()));
    }
}
