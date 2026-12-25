package io.kestra.plugin.superhuman.docs;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import io.kestra.core.models.annotations.Example;
import io.kestra.core.models.annotations.Plugin;
import io.kestra.core.models.tasks.RunnableTask;
import io.kestra.core.runners.RunContext;
import io.kestra.plugin.superhuman.docs.client.SuperhumanDocsConnection;
import io.kestra.plugin.superhuman.docs.exceptions.SuperhumanDocsException;
import io.kestra.plugin.superhuman.docs.models.Table;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.ToString;
import lombok.experimental.SuperBuilder;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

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
    description = "Retrieves all the tables in the specified Superhuman Docs document, following every page of results"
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

        String firstPage = "docs/" + docId + "/tables";
        String nextPage = firstPage;
        List<Table> tables = new ArrayList<>();
        Set<String> seenTokens = new HashSet<>();
        while (nextPage != null) {
            TablePage page = connection.get(nextPage, TablePage.class);
            if (page == null || page.getItems() == null) {
                throw new SuperhumanDocsException(
                    "The API returned a page without a list of tables for document " + docId);
            }
            tables.addAll(page.getItems());

            String token = page.getNextPageToken();
            if (token == null || token.isBlank()) {
                nextPage = null;
            } else if (seenTokens.add(token)) {
                // Built on our own base URL, not nextPageLink, so the API token only ever goes to that host.
                nextPage = firstPage + "?pageToken=" + URLEncoder.encode(token, StandardCharsets.UTF_8);
            } else {
                throw new SuperhumanDocsException(
                    "The API repeated a page token for document " + docId + ", so not all tables can be listed");
            }
        }
        runContext.logger().info("Listed {} tables in document {}", tables.size(), docId);

        return Output.builder()
            .count(tables.size())
            .tables(tables)
            .build();
    }

    @Builder
    @Getter
    public static class Output implements io.kestra.core.models.tasks.Output {
        @Schema(title = "Number of tables")
        private final Integer count;

        @Schema(title = "Tables")
        private final List<Table> tables;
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
