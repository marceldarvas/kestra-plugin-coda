package io.kestra.plugin.superhuman.docs;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import io.kestra.core.models.annotations.Example;
import io.kestra.core.models.annotations.Plugin;
import io.kestra.core.models.tasks.RunnableTask;
import io.kestra.core.runners.RunContext;
import io.kestra.plugin.superhuman.docs.client.SuperhumanDocsConnection;
import io.kestra.plugin.superhuman.docs.models.Table;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.ToString;
import lombok.experimental.SuperBuilder;

import java.util.List;

/**
 * Lists tables in a Superhuman Docs document.
 * <p>
 * This is the concrete {@code @Plugin} task Kestra's scanner requires. The abstract
 * {@link SuperhumanDocsTask} base class is not registered: the annotation processor skips
 * abstract types, and {@code ServiceLoader} cannot instantiate them.
 */
@SuperBuilder
@ToString
@EqualsAndHashCode
@Getter
@NoArgsConstructor
@Schema(
    title = "List tables in a Superhuman Docs document",
    description = "Retrieves the tables in the specified Superhuman Docs document"
)
@Plugin(
    examples = {
        @Example(
            title = "List all tables in a document",
            code = {
                "apiToken: \"{{ secret('SUPERHUMAN_DOCS_API_TOKEN') }}\"",
                "docId: \"abc123xyz\""
            }
        )
    }
)
public class ListTables extends SuperhumanDocsTask implements RunnableTask<ListTables.Output> {

    @Override
    public Output run(RunContext runContext) throws Exception {
        String docId = getDocId(runContext);
        SuperhumanDocsConnection connection = createConnection(runContext);

        TablePage page = connection.get("docs/" + docId + "/tables", TablePage.class);
        List<Table> tables = page.getItems() == null ? List.of() : page.getItems();
        runContext.logger().info("Listed {} tables in document {}", tables.size(), docId);

        return Output.builder()
            .count(tables.size())
            .tables(tables)
            .nextPageToken(page.getNextPageToken())
            .build();
    }

    @Builder
    @Getter
    public static class Output implements io.kestra.core.models.tasks.Output {
        @Schema(title = "Number of tables returned on this page")
        private final Integer count;

        @Schema(title = "Tables")
        private final List<Table> tables;

        @Schema(title = "Next page token", description = "Present when the document has more tables than this page")
        private final String nextPageToken;
    }

    /**
     * Concrete page type so Jackson can bind {@code items} to {@link Table}.
     * {@code PagedResponse<Table>} cannot be passed to {@code get(endpoint, Class)}.
     */
    @Getter
    @NoArgsConstructor
    @JsonIgnoreProperties(ignoreUnknown = true)
    static class TablePage {
        @JsonProperty("items")
        private List<Table> items;

        @JsonProperty("nextPageToken")
        private String nextPageToken;
    }
}
