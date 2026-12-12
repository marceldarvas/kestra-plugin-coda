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
                    {"id": "grid-1", "type": "table", "name": "Tasks"},
                    {"id": "grid-2", "type": "view", "name": "Open tasks", "parentName": "Tasks"}
                  ],
                  "nextPageToken": "tok-2"
                }
                """)));
        RunContext runContext = runContextFactory.of(Map.of());

        ListTables.Output output = task().run(runContext);

        assertThat(output.getCount(), is(2));
        assertThat(output.getTables().get(0).getId(), is("grid-1"));
        assertThat(output.getTables().get(0).getName(), is("Tasks"));
        assertThat(output.getTables().get(1).getType(), is("view"));
        assertThat(output.getTables().get(1).getParentName(), is("Tasks"));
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
