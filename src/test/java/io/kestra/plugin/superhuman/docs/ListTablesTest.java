// ABOUTME: Tests the ListTables task through its run() method against a WireMock stand-in for the API.
// ABOUTME: Covers the happy path, pagination, an empty document, malformed pages and failures.
package io.kestra.plugin.superhuman.docs;

import com.github.tomakehurst.wiremock.junit5.WireMockExtension;
import io.kestra.core.junit.annotations.KestraTest;
import io.kestra.core.models.property.Property;
import io.kestra.core.runners.RunContext;
import io.kestra.core.runners.RunContextFactory;
import io.kestra.plugin.superhuman.docs.exceptions.SuperhumanDocsAuthenticationException;
import io.kestra.plugin.superhuman.docs.exceptions.SuperhumanDocsException;
import io.kestra.plugin.superhuman.docs.models.Table;
import jakarta.inject.Inject;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.List;
import java.util.Map;

import static com.github.tomakehurst.wiremock.client.WireMock.*;
import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.wireMockConfig;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.assertThrows;

@KestraTest
class ListTablesTest {
    private static final String FIRST_PAGE = "/apis/v1/docs/doc1/tables";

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
                  "href": "https://coda.io/apis/v1/docs/doc1/tables"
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

    @Test
    void returnsTheTablesOfEveryPageInOrder() throws Exception {
        // The next page link points somewhere the task must not go: it only ever requests its own base URL.
        stubPage(FIRST_PAGE, """
            {"items": [{"id": "grid-1"}, {"id": "grid-2"}], "nextPageToken": "tok-2",
             "nextPageLink": "%s/elsewhere"}
            """.formatted(wireMock.baseUrl()));
        stubPage(FIRST_PAGE + "?pageToken=tok-2", """
            {"items": [{"id": "grid-3"}], "nextPageToken": "tok-3"}
            """);
        stubPage(FIRST_PAGE + "?pageToken=tok-3", """
            {"items": [{"id": "grid-4"}]}
            """);

        ListTables.Output output = task().run(runContextFactory.of(Map.of()));

        assertThat(output.getCount(), is(4));
        assertThat(output.getTables().stream().map(Table::getId).toList(),
            contains("grid-1", "grid-2", "grid-3", "grid-4"));
        wireMock.verify(getRequestedFor(urlEqualTo(FIRST_PAGE + "?pageToken=tok-2"))
            .withHeader("Authorization", equalTo("Bearer test-token")));
        wireMock.verify(0, getRequestedFor(urlPathEqualTo("/elsewhere")));
    }

    @Test
    void sendsThePageTokenUrlEncoded() throws Exception {
        stubPage(FIRST_PAGE, """
            {"items": [{"id": "grid-1"}], "nextPageToken": "a+b/c=d&e%f#g h"}
            """);
        stubPage(FIRST_PAGE + "?pageToken=a%2Bb%2Fc%3Dd%26e%25f%23g+h", """
            {"items": [{"id": "grid-2"}]}
            """);

        ListTables.Output output = task().run(runContextFactory.of(Map.of()));

        assertThat(output.getCount(), is(2));
    }

    @Test
    void continuesPastAnEmptyPageThatHasAToken() throws Exception {
        stubPage(FIRST_PAGE, """
            {"items": [], "nextPageToken": "tok-2"}
            """);
        stubPage(FIRST_PAGE + "?pageToken=tok-2", """
            {"items": [{"id": "grid-1"}]}
            """);

        ListTables.Output output = task().run(runContextFactory.of(Map.of()));

        assertThat(output.getCount(), is(1));
    }

    @Test
    @Timeout(30)
    void blankPageTokenEndsTheList() throws Exception {
        for (String token : List.of("", " ")) {
            wireMock.resetAll();
            stubPage(FIRST_PAGE, """
                {"items": [{"id": "grid-1"}], "nextPageToken": "%s"}
                """.formatted(token));

            ListTables.Output output = task().run(runContextFactory.of(Map.of()));

            assertThat(output.getCount(), is(1));
            wireMock.verify(1, getRequestedFor(anyUrl()));
        }
    }

    @Test
    @Timeout(30)
    void repeatedPageTokenFailsTheTask() {
        stubPage(FIRST_PAGE, """
            {"items": [{"id": "grid-1"}], "nextPageToken": "A"}
            """);
        stubPage(FIRST_PAGE + "?pageToken=A", """
            {"items": [{"id": "grid-2"}], "nextPageToken": "A"}
            """);

        SuperhumanDocsException e = assertThrows(
            SuperhumanDocsException.class,
            () -> task().run(runContextFactory.of(Map.of()))
        );
        assertThat(e.getMessage(), containsString("repeated a page token"));
    }

    @Test
    @Timeout(30)
    void pageTokenCycleFailsTheTask() {
        stubPage(FIRST_PAGE, """
            {"items": [{"id": "grid-1"}], "nextPageToken": "A"}
            """);
        stubPage(FIRST_PAGE + "?pageToken=A", """
            {"items": [{"id": "grid-2"}], "nextPageToken": "B"}
            """);
        stubPage(FIRST_PAGE + "?pageToken=B", """
            {"items": [{"id": "grid-3"}], "nextPageToken": "A"}
            """);

        SuperhumanDocsException e = assertThrows(
            SuperhumanDocsException.class,
            () -> task().run(runContextFactory.of(Map.of()))
        );
        assertThat(e.getMessage(), containsString("repeated a page token"));
    }

    @Test
    void errorOnALaterPageFailsTheTask() {
        stubPage(FIRST_PAGE, """
            {"items": [{"id": "grid-1"}], "nextPageToken": "tok-2"}
            """);
        wireMock.stubFor(get(urlEqualTo(FIRST_PAGE + "?pageToken=tok-2"))
            .willReturn(aResponse().withStatus(500)));

        SuperhumanDocsException e = assertThrows(
            SuperhumanDocsException.class,
            () -> task().run(runContextFactory.of(Map.of()))
        );
        assertThat(e.getStatusCode(), is(500));
    }

    @Test
    void pageWithoutItemsFailsTheTask() {
        stubPage(FIRST_PAGE, """
            {"items": [{"id": "grid-1"}], "nextPageToken": "tok-2"}
            """);
        for (String body : List.of("", "null", "{}", "{\"items\": null}")) {
            stubPage(FIRST_PAGE + "?pageToken=tok-2", body);

            SuperhumanDocsException e = assertThrows(
                SuperhumanDocsException.class,
                () -> task().run(runContextFactory.of(Map.of())),
                "page body: " + body
            );
            assertThat(e.getMessage(), containsString("without a list of tables"));
        }
    }

    @Test
    void firstPageWithoutItemsFailsTheTask() {
        stubPage(FIRST_PAGE, "{}");

        SuperhumanDocsException e = assertThrows(
            SuperhumanDocsException.class,
            () -> task().run(runContextFactory.of(Map.of()))
        );
        assertThat(e.getMessage(), containsString("without a list of tables"));
    }

    private static void stubPage(String url, String body) {
        wireMock.stubFor(get(urlEqualTo(url)).willReturn(okJson(body)));
    }
}
