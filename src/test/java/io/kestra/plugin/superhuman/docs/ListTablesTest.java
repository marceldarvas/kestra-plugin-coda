// ABOUTME: Tests the ListTables task through its run() method against a WireMock stand-in for the API.
// ABOUTME: Covers the happy path, pagination output, an empty document and an auth failure.
package io.kestra.plugin.superhuman.docs;

import com.github.tomakehurst.wiremock.junit5.WireMockExtension;
import io.kestra.core.junit.annotations.KestraTest;
import io.kestra.core.models.property.Property;
import io.kestra.core.runners.RunContext;
import io.kestra.core.runners.RunContextFactory;
import io.kestra.plugin.superhuman.docs.exceptions.SuperhumanDocsAuthenticationException;
import jakarta.inject.Inject;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.Map;

import static com.github.tomakehurst.wiremock.client.WireMock.*;
import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.wireMockConfig;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.assertThrows;

@KestraTest
class ListTablesTest {
    @RegisterExtension
    static WireMockExtension wireMock = WireMockExtension.newInstance()
        .options(wireMockConfig().dynamicPort())
        .build();

    @Inject
    private RunContextFactory runContextFactory;

    private ListTables task() {
        return ListTables.builder()
            .id("list")
            .type(ListTables.class.getName())
            .apiToken(Property.ofValue("test-token"))
            .docId(Property.ofValue("doc1"))
            .baseUrl(Property.ofValue(wireMock.baseUrl() + "/apis/v1"))
            .build();
    }

    @Test
    void listsTablesOfTheDocument() throws Exception {
        wireMock.stubFor(get(urlEqualTo("/apis/v1/docs/doc1/tables"))
            .willReturn(okJson("""
                {
                  "items": [
                    {
                      "id": "grid-1",
                      "type": "table",
                      "tableType": "table",
                      "href": "https://coda.io/apis/v1/docs/doc1/tables/grid-1",
                      "browserLink": "https://coda.io/d/_ddoc1#Tasks_tugrid-1",
                      "name": "Tasks",
                      "parent": {
                        "id": "canvas-1",
                        "type": "page",
                        "href": "https://coda.io/apis/v1/docs/doc1/pages/canvas-1",
                        "browserLink": "https://coda.io/d/_ddoc1/Projects_sucanvas-1",
                        "name": "Projects"
                      }
                    },
                    {
                      "id": "table-2",
                      "type": "table",
                      "tableType": "view",
                      "href": "https://coda.io/apis/v1/docs/doc1/tables/table-2",
                      "browserLink": "https://coda.io/d/_ddoc1#Open-tasks_tutable-2",
                      "name": "Open tasks",
                      "parent": {
                        "id": "canvas-2",
                        "type": "page",
                        "href": "https://coda.io/apis/v1/docs/doc1/pages/canvas-2",
                        "browserLink": "https://coda.io/d/_ddoc1/Today_sucanvas-2",
                        "name": "Today"
                      }
                    }
                  ],
                  "href": "https://coda.io/apis/v1/docs/doc1/tables",
                  "nextPageToken": "tok-2",
                  "nextPageLink": "https://coda.io/apis/v1/docs/doc1/tables?pageToken=tok-2"
                }
                """)));
        RunContext runContext = runContextFactory.of(Map.of());

        ListTables.Output output = task().run(runContext);

        assertThat(output.getCount(), is(2));
        assertThat(output.getTables().get(0).getId(), is("grid-1"));
        assertThat(output.getTables().get(0).getName(), is("Tasks"));
        assertThat(output.getTables().get(0).getTableType(), is("table"));
        assertThat(output.getTables().get(0).getParent().getId(), is("canvas-1"));
        assertThat(output.getTables().get(0).getParent().getName(), is("Projects"));
        assertThat(output.getTables().get(1).getType(), is("table"));
        assertThat(output.getTables().get(1).getTableType(), is("view"));
        assertThat(output.getTables().get(1).getHref(), is("https://coda.io/apis/v1/docs/doc1/tables/table-2"));
        assertThat(output.getTables().get(1).getParent().getName(), is("Today"));
        assertThat(output.getNextPageToken(), is("tok-2"));
        wireMock.verify(getRequestedFor(urlEqualTo("/apis/v1/docs/doc1/tables"))
            .withHeader("Authorization", equalTo("Bearer test-token")));
    }

    @Test
    void documentWithoutTablesReturnsEmptyList() throws Exception {
        wireMock.stubFor(get(urlEqualTo("/apis/v1/docs/doc1/tables"))
            .willReturn(okJson("""
                {"items": []}
                """)));

        ListTables.Output output = task().run(runContextFactory.of(Map.of()));

        assertThat(output.getCount(), is(0));
        assertThat(output.getTables(), empty());
        assertThat(output.getNextPageToken(), nullValue());
    }

    @Test
    void rejectedTokenFailsTheTask() {
        wireMock.stubFor(get(urlEqualTo("/apis/v1/docs/doc1/tables"))
            .willReturn(aResponse().withStatus(401)));

        SuperhumanDocsAuthenticationException e = assertThrows(
            SuperhumanDocsAuthenticationException.class,
            () -> task().run(runContextFactory.of(Map.of()))
        );
        assertThat(e.getStatusCode(), is(401));
    }
}
