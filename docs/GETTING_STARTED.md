# Getting Started with Superhuman Docs Plugin Development

This guide will help you get started with developing the Kestra Superhuman Docs (formerly Coda) plugin quickly.

## Prerequisites

- Java 25 or higher (required by Kestra 2.0)
- Gradle (included via wrapper)
- Docker (for local Kestra development)
- A Superhuman Docs account with API access
- An IDE (IntelliJ IDEA, VS Code, or Eclipse)

## Step 1: Set Up Your Development Environment

### Clone the Repository

```bash
git clone https://github.com/marceldarvas/kestra-plugin-coda.git
cd kestra-plugin-coda
```

### Verify Java Version

```bash
java -version
# Should show Java 25 or higher
```

### Run Tests

```bash
./gradlew check --parallel
```

This will compile the code and run existing tests to ensure everything is working.

## Step 2: Get Your Superhuman Docs API Token

1. Sign in to [Superhuman Docs](https://docs.superhuman.com)
2. Open your Superhuman Docs account settings and find the API settings
3. Generate a new API token
4. Copy the token (you'll need it for testing)

⚠️ **Important**: Keep your API token secure! Never commit it to version control.

## Step 3: Create a Test Superhuman Docs Document

For development and testing, create a simple test document:

1. Create a new Superhuman Docs doc
2. Add a table named "Test Tasks" with these columns:
   - Task Name (Text)
   - Status (Select: Not Started, In Progress, Completed)
   - Priority (Number)
   - Due Date (Date)
3. Add a few sample rows
4. Note the document ID from the URL: `https://docs.superhuman.com/d/_dABC123XYZ` → `ABC123XYZ`

## Step 4: Test the Superhuman Docs API Manually

Before coding, verify API access with curl:

```bash
# List your documents
curl -X GET "https://coda.io/apis/v1/docs" \
  -H "Authorization: Bearer YOUR_API_TOKEN"

# List tables in your test document
curl -X GET "https://coda.io/apis/v1/docs/YOUR_DOC_ID/tables" \
  -H "Authorization: Bearer YOUR_API_TOKEN"

# List columns in a table
curl -X GET "https://coda.io/apis/v1/docs/YOUR_DOC_ID/tables/YOUR_TABLE_ID/columns" \
  -H "Authorization: Bearer YOUR_API_TOKEN"
```

If these work, you're ready to start coding!

## Step 5: Project Structure Overview

```
kestra-plugin-coda/
├── src/
│   ├── main/
│   │   └── java/
│   │       └── io/kestra/plugin/
│   │           └── superhuman/docs/
│   │               ├── SuperhumanDocsTask.java  # shipped base class
│   │               ├── ListTables.java          # shipped
│   │               ├── GetTable.java            # create this
│   │               └── ...
│   └── test/
│       └── java/
│           └── io/kestra/plugin/
│               └── superhuman/docs/
│                   ├── ListTablesTest.java  # shipped
│                   └── GetTableTest.java    # create this
├── docs/                              # Documentation (already created)
├── build.gradle                       # Build configuration
└── README.md
```

## Step 6: Create the Next Task — GetTable

`ListTables` already ships. It extends `SuperhumanDocsTask`, which owns `apiToken`, `docId`, and the connection. Do not recreate `ListTables`, and do not extend `Task` directly.

Create `src/main/java/io/kestra/plugin/superhuman/docs/GetTable.java`:

```java
package io.kestra.plugin.superhuman.docs;

import io.kestra.core.models.annotations.Example;
import io.kestra.core.models.annotations.Plugin;
import io.kestra.core.models.property.Property;
import io.kestra.core.models.tasks.RunnableTask;
import io.kestra.core.runners.RunContext;
import io.kestra.plugin.superhuman.docs.client.SuperhumanDocsConnection;
import io.kestra.plugin.superhuman.docs.models.Table;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import lombok.Builder;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.ToString;
import lombok.experimental.SuperBuilder;

/**
 * Fetches one table from a Superhuman Docs document.
 */
@SuperBuilder
@ToString
@EqualsAndHashCode
@Getter
@NoArgsConstructor
@Schema(
    title = "Get one table in a Superhuman Docs document",
    description = "Retrieves one table by id from the specified Superhuman Docs document"
)
@Plugin(
    examples = {
        @Example(
            title = "Get a table",
            code = {
                "apiToken: \"{{ secret('SUPERHUMAN_DOCS_API_TOKEN') }}\"",
                "docId: \"abc123xyz\"",
                "tableId: \"grid-123\""
            }
        )
    }
)
public class GetTable extends SuperhumanDocsTask implements RunnableTask<GetTable.Output> {

    @Schema(
        title = "Table ID",
        description = "The id of the table to retrieve"
    )
    @NotNull
    private Property<String> tableId;

    @Override
    public Output run(RunContext runContext) throws Exception {
        String docId = getDocId(runContext);
        String renderedTableId = runContext.render(tableId).as(String.class).orElseThrow();
        SuperhumanDocsConnection connection = createConnection(runContext);

        Table table = connection.get(
            "docs/" + docId + "/tables/" + renderedTableId,
            Table.class
        );
        runContext.logger().info("Fetched table {} in document {}", renderedTableId, docId);

        return Output.builder()
            .table(table)
            .build();
    }

    @Builder
    @Getter
    public static class Output implements io.kestra.core.models.tasks.Output {
        @Schema(title = "Table")
        private final Table table;
    }
}
```

`apiToken` and `docId` come from `SuperhumanDocsTask`. OkHttp and Jackson are already on the compile classpath, inside `SuperhumanDocsConnection`. Do not add them again, and do not call OkHttp from the task.

## Step 7: Create a Test

Create `src/test/java/io/kestra/plugin/superhuman/docs/GetTableTest.java`. Do not edit `ListTablesTest`. The shipped test is the pattern: WireMock stands in for the API, and `baseUrl` points the task at the stub.

```java
// ABOUTME: Tests GetTable through run() against a WireMock stand-in for the API.
// ABOUTME: Covers fetching one table by id.
package io.kestra.plugin.superhuman.docs;

import com.github.tomakehurst.wiremock.junit5.WireMockExtension;
import io.kestra.core.junit.annotations.KestraTest;
import io.kestra.core.models.property.Property;
import io.kestra.core.runners.RunContextFactory;
import jakarta.inject.Inject;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.Map;

import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.okJson;
import static com.github.tomakehurst.wiremock.client.WireMock.urlEqualTo;
import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.wireMockConfig;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.is;

@KestraTest
class GetTableTest {
    @RegisterExtension
    static WireMockExtension wireMock = WireMockExtension.newInstance()
        .options(wireMockConfig().dynamicPort())
        .build();

    @Inject
    private RunContextFactory runContextFactory;

    @Test
    void fetchesOneTable() throws Exception {
        wireMock.stubFor(get(urlEqualTo("/apis/v1/docs/doc1/tables/grid-1"))
            .willReturn(okJson("""
                {
                  "id": "grid-1",
                  "type": "table",
                  "tableType": "table",
                  "name": "Tasks"
                }
                """)));

        GetTable task = GetTable.builder()
            .id("get")
            .type(GetTable.class.getName())
            .apiToken(Property.ofValue("test-token"))
            .docId(Property.ofValue("doc1"))
            .tableId(Property.ofValue("grid-1"))
            .baseUrl(Property.ofValue(wireMock.baseUrl() + "/apis/v1"))
            .build();

        GetTable.Output output = task.run(runContextFactory.of(Map.of()));

        assertThat(output.getTable().getId(), is("grid-1"));
    }
}
```

## Step 8: Build and Test

```bash
./gradlew test
```

`GetTableTest` stubs the API with WireMock, so it does not need a token. `ListTablesLiveTest` calls the real API and runs only when both `SUPERHUMAN_DOCS_API_TOKEN` and `SUPERHUMAN_DOCS_DOC_ID` are set.

## Step 9: Test Locally with Kestra

### Build the plugin JAR

```bash
./gradlew shadowJar
```

### Run Kestra with the plugin mounted

`docker-compose.yml` mounts `build/libs` onto `/app/plugins`. The `Dockerfile` does not copy the jar. From the repo root:

```bash
docker compose up
```

Rerun `./gradlew shadowJar` and restart Compose after you change the plugin.

### Provide the API token

Open-source Kestra has no secret store in the UI. It reads environment variables named `SECRET_<KEY>` at startup and base64-decodes the values. `secret('SUPERHUMAN_DOCS_API_TOKEN')` reads `SECRET_SUPERHUMAN_DOCS_API_TOKEN`.

Create a gitignored `.env` with the raw token:

```
SUPERHUMAN_DOCS_API_TOKEN=your-api-token
```

Encode it. `openssl base64 -A` keeps the value on one line, which Compose requires:

```bash
while IFS='=' read -r key value; do
    echo "SECRET_$key=$(echo -n "$value" | openssl base64 -A)";
done < .env > .env_encoded
```

Create a gitignored `docker-compose.override.yml`. Compose merges that file on its own. Without it, the committed Compose file still starts:

```yaml
services:
  app:
    env_file:
      - .env_encoded
```

Restart Compose after you add or change the secret. If a value is not valid base64, Kestra logs `Could not decode secret` at startup and skips it.

### Smoke-test the shipped task

Open http://localhost:8080 and create a flow. This exercises `ListTables`, which is already in the jar. `GetTable` is covered by `GetTableTest` until that class is part of the plugin.

```yaml
id: test-superhuman-docs-plugin
namespace: io.kestra.tests

tasks:
  - id: list_tables
    type: io.kestra.plugin.superhuman.docs.ListTables
    apiToken: "{{ secret('SUPERHUMAN_DOCS_API_TOKEN') }}"
    docId: "your-doc-id"
```

## Step 10: Follow the Implementation Roadmap

The connection, models, exceptions, and first-page `ListTables` already exist. Still open from the foundation work: a connection-validation task, and following pages after the first `nextPageToken`. This guide is the next task, `GetTable`. After that, follow the [Implementation Roadmap](./IMPLEMENTATION_ROADMAP.md):

1. **Phase 2**: The remaining read operations (`ListColumns`, `ListRows`, and the rest)
2. **Phase 3**: Write operations (`InsertRow`, `UpdateRow`, and the rest)
3. **Phase 4**: Automation support
4. **Phase 5**: Polish and optimize

## Development Tips

### Use Logging Effectively

```java
Logger logger = runContext.logger();
logger.debug("Debug message with context: {}", variable);
logger.info("Important information");
logger.warn("Warning message");
logger.error("Error occurred", exception);
```

### Handle Errors Gracefully

`SuperhumanDocsConnection` throws `SuperhumanDocsException` (and its auth, rate-limit, and not-found subclasses). The message already includes the HTTP status when the API sent one. Let it propagate, or log and rethrow:

```java
try {
    Table table = connection.get("docs/" + docId + "/tables/" + renderedTableId, Table.class);
    return Output.builder().table(table).build();
} catch (SuperhumanDocsException e) {
    runContext.logger().error("Superhuman Docs request failed: {}", e.getMessage());
    throw e;
}
```

### Use Property<T> for Dynamic Values

Task-specific inputs are `Property` fields. `apiToken` and `docId` already live on `SuperhumanDocsTask`. Render the field you add:

```java
@Schema(title = "Table ID")
@NotNull
private Property<String> tableId;

// In run() method:
String renderedTableId = runContext.render(tableId).as(String.class).orElseThrow();
```

### Extend the existing base class

`SuperhumanDocsTask` already owns `apiToken`, `docId`, and the hidden `baseUrl`. A new task extends it and calls `getDocId(runContext)` and `createConnection(runContext)`. Do not declare those fields again, and do not build an HTTP client inside the task.

## Testing Strategy

### Unit Tests
- Mock HTTP responses
- Test input validation
- Test error handling

### Integration Tests
- Use actual Superhuman Docs API
- Create/cleanup test data
- Test pagination and edge cases

### Local Testing with Kestra
- Build and run locally
- Create test flows
- Verify outputs

## Resources

- **[Superhuman Docs API Guide](./SUPERHUMAN_DOCS_API_GUIDE.md)** - Complete API reference
- **[Quick Reference](./QUICK_REFERENCE.md)** - Handy cheat sheet
- **[Implementation Roadmap](./IMPLEMENTATION_ROADMAP.md)** - Development plan
- **[Kestra Plugin Guide](https://kestra.io/docs/plugin-developer-guide/)** - Official Kestra docs

## Need Help?

- **Superhuman Docs API Issues**: Check the [Coda community forum](https://community.coda.io/) (legacy Coda link)
- **Kestra Plugin Issues**: Check [Kestra Docs](https://kestra.io/docs)
- **General Questions**: Create an issue in this repository

## Next Steps

1. ✅ Complete this getting started guide
2. 📖 Review the [Superhuman Docs API Guide](./SUPERHUMAN_DOCS_API_GUIDE.md)
3. 🗺️ Follow the [Implementation Roadmap](./IMPLEMENTATION_ROADMAP.md)
4. 💻 Start coding!
5. 🧪 Write tests
6. 📝 Document your work
7. 🚀 Ship it!

Good luck with your Superhuman Docs plugin development! 🎉
