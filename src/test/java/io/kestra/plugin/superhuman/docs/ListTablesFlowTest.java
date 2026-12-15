// ABOUTME: Runs a flow that uses ListTables on the embedded Kestra runner, with WireMock standing in for the API.
// ABOUTME: Proves the task type resolves in Kestra and its outputs reach the execution.
package io.kestra.plugin.superhuman.docs;

import com.github.tomakehurst.wiremock.junit5.WireMockExtension;
import io.kestra.core.junit.annotations.KestraTest;
import io.kestra.core.junit.annotations.LoadFlows;
import io.kestra.core.models.executions.Execution;
import io.kestra.core.models.flows.State;
import io.kestra.core.runners.TestRunnerUtils;
import io.kestra.core.services.TaskOutputService;
import jakarta.inject.Inject;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.List;
import java.util.Map;

import static com.github.tomakehurst.wiremock.client.WireMock.*;
import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.wireMockConfig;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.*;

@KestraTest(startRunner = true)
class ListTablesFlowTest {
    @RegisterExtension
    static WireMockExtension wireMock = WireMockExtension.newInstance()
        .options(wireMockConfig().dynamicPort())
        .build();

    @Inject
    private TestRunnerUtils runnerUtils;

    // Since Kestra 2.0, task outputs are no longer stored on the execution.
    @Inject
    private TaskOutputService taskOutputService;

    @Test
    @LoadFlows({"flows/list-tables.yaml"})
    @SuppressWarnings("unchecked")
    void flowListsTables() throws Exception {
        wireMock.stubFor(get(urlEqualTo("/apis/v1/docs/doc1/tables"))
            .willReturn(okJson("""
                {"items": [{
                  "id": "grid-1", "type": "table", "tableType": "table", "name": "Tasks",
                  "href": "https://coda.io/apis/v1/docs/doc1/tables/grid-1",
                  "browserLink": "https://coda.io/d/_ddoc1#Tasks_tugrid-1",
                  "parent": {"id": "canvas-1", "type": "page", "name": "Projects",
                    "href": "https://coda.io/apis/v1/docs/doc1/pages/canvas-1",
                    "browserLink": "https://coda.io/d/_ddoc1/Projects_sucanvas-1"}
                }]}
                """)));

        Execution execution = runnerUtils.runOne(
            "main",
            "io.kestra.plugin.superhuman.docs",
            "list-tables",
            null,
            (flow, exec) -> Map.of("baseUrl", wireMock.baseUrl() + "/apis/v1")
        );

        assertThat(execution.getState().getCurrent(), is(State.Type.SUCCESS));
        Map<String, Object> outputs = taskOutputService.getOutputs(execution.getTaskRunList().getFirst());
        assertThat(outputs.get("count"), is(1));
        List<Map<String, Object>> tables = (List<Map<String, Object>>) outputs.get("tables");
        assertThat(tables.getFirst().get("name"), is("Tasks"));
        wireMock.verify(getRequestedFor(urlEqualTo("/apis/v1/docs/doc1/tables"))
            .withHeader("Authorization", equalTo("Bearer test-token")));
    }
}
