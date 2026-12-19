# Superhuman Docs Plugin Implementation Roadmap

This document outlines the recommended approach for implementing Superhuman Docs (formerly Coda) plugin features in Kestra.

## Phase 1: Foundation (Core Infrastructure)

### 1.1 Authentication & Configuration
- [x] `SuperhumanDocsConnection` manages API credentials and the HTTP client
- [x] Tasks read the API token through Kestra secrets (`{{ secret('SUPERHUMAN_DOCS_API_TOKEN') }}`)
- [ ] Connection-validation task

The HTTP client and Jackson are already on the compile classpath. See [Dependencies](#dependencies).

**Base class.** This is the shipped `SuperhumanDocsTask`. Copy this shape:

```java
@SuperBuilder
@ToString
@EqualsAndHashCode
@Getter
@NoArgsConstructor
public abstract class SuperhumanDocsTask extends Task {
    @Schema(title = "Superhuman Docs API Token", description = "Your Superhuman Docs API token")
    @NotNull
    protected Property<String> apiToken;

    @Schema(title = "Document ID", description = "The Superhuman Docs document ID")
    @NotNull
    protected Property<String> docId;

    @Schema(title = "API base URL", description = "Base URL of the Superhuman Docs REST API. Only tests point it elsewhere.")
    // @Hidden, not @PluginProperty(hidden = true): Kestra applies the latter only to fields declared on the
    // generated class itself, so subclasses such as ListTables would still show this inherited field.
    @Hidden
    @Builder.Default
    protected Property<String> baseUrl = Property.ofValue(SuperhumanDocsConnection.DEFAULT_BASE_URL);

    protected SuperhumanDocsConnection createConnection(RunContext runContext) throws Exception {
        Logger logger = runContext.logger();
        String renderedApiToken = runContext.render(apiToken).as(String.class).orElseThrow();
        String renderedBaseUrl = runContext.render(baseUrl).as(String.class)
            .orElse(SuperhumanDocsConnection.DEFAULT_BASE_URL);

        logger.debug("Creating Superhuman Docs API connection");
        return new SuperhumanDocsConnection(renderedApiToken, logger, renderedBaseUrl);
    }

    protected String getDocId(RunContext runContext) throws Exception {
        return runContext.render(docId).as(String.class).orElseThrow();
    }
}
```

### 1.2 Common Models & DTOs
- [x] Response models: `Table`, `Column`, `Row`, `RowCell`, `RowReference`, `PageReference`, `PagedResponse`
- [x] Request models: `InsertRowsRequest`, `UpdateRowRequest`
- [ ] Follow pagination (`ListTables` returns `nextPageToken` for the first page and does not request the next page)
- [x] Exception classes: `SuperhumanDocsException` and the auth, rate-limit, and not-found subclasses

**Key Models:**
- `Table`
- `Column`
- `Row`
- `RowCell`
- `PagedResponse<T>`

---

## Phase 2: Read Operations (Discovery & Retrieval)

### 2.1 Table Operations
- [x] `ListTables` — list tables in a document (first page, plus `nextPageToken`)
  - Input: `docId` and `apiToken`, both on `SuperhumanDocsTask`
  - Output: `count`, `tables`, `nextPageToken`
  - Implementation: `src/main/java/io/kestra/plugin/superhuman/docs/ListTables.java`
- [ ] `GetTable` — get one table
  - Input: `docId`, `tableId`
  - Output: a Kestra `Output` holding one `Table`
  - Walkthrough: [Getting Started](./GETTING_STARTED.md) step 6

### 2.2 Column Operations
- [ ] `ListColumns` - List all columns in a table
  - Input: docId, tableId
  - Output: List of columns with types and metadata
- [ ] `GetColumn` - Get details of a specific column
  - Input: docId, tableId, columnId
  - Output: Column metadata

### 2.3 Row Operations
- [ ] `ListRows` - List rows in a table with pagination
  - Input: docId, tableId, optional filters
  - Output: List of rows with values
- [ ] `GetRow` - Get a specific row
  - Input: docId, tableId, rowId
  - Output: Row data

**Advanced Options:**
- Support for `limit`, `pageToken` parameters
- Filter by column values (if API supports)
- Sort by column
- Return only visible rows option

---

## Phase 3: Write Operations (Data Manipulation)

### 3.1 Insert Operations
- [ ] `InsertRow` - Insert a single row
  - Input: docId, tableId, cell values (Map<columnId, value>)
  - Output: Created row ID and metadata
- [ ] `InsertRows` - Batch insert multiple rows
  - Input: docId, tableId, list of rows
  - Output: List of created row IDs

**Task Example:**
```java
@Schema(title = "Insert Row", description = "Insert a new row into a Superhuman Docs table")
public class InsertRow extends SuperhumanDocsTask implements RunnableTask<InsertRow.Output> {
    @Schema(title = "Table ID")
    @NotNull
    private Property<String> tableId;
    
    @Schema(title = "Cell Values", description = "Map of column IDs to values")
    @NotNull
    private Property<Map<String, Object>> cells;
    
    @Override
    public Output run(RunContext runContext) throws Exception {
        // Implementation
    }
}
```

### 3.2 Update Operations
- [ ] `UpdateRow` - Update an existing row
  - Input: docId, tableId, rowId, cell values
  - Output: Updated row metadata

### 3.3 Upsert Operations
- [ ] `UpsertRow` - Insert or update based on key column
  - Input: docId, tableId, cell values, key columns
  - Output: Upserted row ID and operation type (inserted/updated)
- [ ] `UpsertRows` - Batch upsert multiple rows
  - Input: docId, tableId, list of rows, key columns
  - Output: List of upserted row IDs

**Important Features:**
- Validate column types before sending
- Support for different data types (text, number, date, select, etc.)
- Handle calculated columns (read-only)

### 3.4 Delete Operations
- [ ] `DeleteRow` - Delete a row
  - Input: docId, tableId, rowId
  - Output: Success confirmation
- [ ] `DeleteRows` - Batch delete multiple rows
  - Input: docId, tableId, list of rowIds
  - Output: Count of deleted rows

---

## Phase 4: Automation & Webhooks

### 4.1 Webhook Trigger
- [ ] `TriggerWebhook` — trigger a Superhuman Docs automation via webhook
  - Input: webhook URL, payload
  - Output: success confirmation and response

This task is not designed yet. Do not extend `Task` and redeclare `apiToken`. Do not send the docs API token to a caller-supplied URL through `SuperhumanDocsConnection`: an endpoint that starts with `http` is used as-is, and the connection adds the bearer token to every request.

### 4.2 Webhook Receiver (Optional)
- [ ] Create Kestra trigger that listens for Superhuman Docs webhooks
- [ ] Parse incoming webhook payloads
- [ ] Validate webhook authentication

---

## Phase 5: Advanced Features (Optional)

### 5.1 Formulas & Calculations
- [ ] Support for reading calculated column values
- [ ] Note: Cannot write to calculated columns (API limitation)

### 5.2 Bulk Operations
- [ ] Optimize batch operations with concurrent requests
- [ ] Implement bulk row operations with progress tracking
- [ ] Add retry logic for failed rows in batch operations

### 5.3 Schema Discovery
- [ ] `InferSchema` - Analyze table structure and suggest column mappings
- [ ] Generate column type mappings for data validation

### 5.4 Data Sync
- [ ] `SyncFromSuperhumanDocs` - Pull data from Superhuman Docs and store in Kestra internal storage
- [ ] `SyncToSuperhumanDocs` - Push data from Kestra to Superhuman Docs tables
- [ ] Support for incremental syncs based on timestamps

---

## Testing Strategy

### Unit Tests
- [ ] Test each task independently with mocked HTTP responses
- [ ] Validate input parameter validation
- [ ] Test error handling and edge cases

**Example:**
```java
@Test
void testListTables() throws Exception {
    // Mock HTTP client response
    // Create task with test inputs
    // Verify output structure
}
```

### Integration Tests
- [ ] Test against actual Superhuman Docs API (requires test account)
- [ ] Create test document with known structure
- [ ] Verify CRUD operations end-to-end
- [ ] Test pagination with large datasets

### Test Fixtures
- [ ] Create sample Superhuman Docs document for testing
- [ ] Generate test data for various column types
- [ ] Document test setup in README

---

## Documentation Requirements

### Task Documentation
Each task should include:
- [ ] Clear description and purpose
- [ ] Input parameter descriptions with examples
- [ ] Output structure documentation
- [ ] At least 2-3 usage examples
- [ ] Common error scenarios and solutions

### Plugin Documentation
- [ ] README with plugin overview
- [ ] Getting started guide
- [ ] Authentication setup instructions
- [ ] Complete API coverage matrix
- [ ] Troubleshooting guide
- [ ] Changelog

---

## Code Quality & Best Practices

### Code Standards
- [ ] Follow Kestra plugin conventions
- [ ] Use Lombok for boilerplate reduction
- [ ] Implement proper logging (SLF4J)
- [ ] Add comprehensive JavaDoc comments
- [ ] Follow Java naming conventions

### Error Handling
- [ ] Wrap API exceptions in meaningful error messages
- [ ] Implement retry logic with exponential backoff
- [ ] Handle rate limiting (HTTP 429)
- [ ] Validate inputs before API calls
- [ ] Return detailed error information in task outputs

### Performance
- [ ] Implement connection pooling for HTTP client
- [ ] Cache table/column metadata when appropriate
- [ ] Support pagination for large datasets
- [ ] Minimize API calls with batch operations
- [ ] Add configurable timeouts

### Security
- [ ] Never log API tokens
- [ ] Use Kestra's secret management
- [ ] Validate webhook signatures (if available)
- [ ] Sanitize user inputs
- [ ] Follow security best practices for HTTP clients

---

## Dependencies

These are already declared in `build.gradle`. Do not add a second HTTP or JSON stack. Tasks call `SuperhumanDocsConnection`; they do not construct a client.

- HTTP client: `com.squareup.okhttp3:okhttp:5.3.2`
- JSON: `com.fasterxml.jackson.core:jackson-databind:2.21.0` and `jackson-annotations:2.21.0`
- Validation: `jakarta.validation:jakarta.validation-api:3.1.1`
- Tests: `org.wiremock:wiremock-jetty12` (version from the Kestra platform BOM) and `org.mockito:mockito-core:5.23.0`

SLF4J comes from Kestra.

---

## Implementation Checklist

### Phase 1: Foundation
- [x] Set up project structure
- [x] Add dependencies
- [x] Create base classes and interfaces
- [x] Implement authentication
- [x] Create common models
- [x] Set up logging
- [ ] Connection-validation task
- [ ] Follow pagination past the first page

### Phase 2: Read Operations
- [x] Implement ListTables (first page and `nextPageToken`)
- [ ] Implement GetTable
- [ ] Implement ListColumns
- [ ] Implement ListRows
- [ ] Add pagination support
- [ ] Create unit tests for the remaining read tasks
- [ ] Write documentation for the remaining read tasks

### Phase 3: Write Operations
- [ ] Implement InsertRow/InsertRows
- [ ] Implement UpdateRow
- [ ] Implement UpsertRow/UpsertRows
- [ ] Implement DeleteRow
- [ ] Add data validation
- [ ] Create integration tests

### Phase 4: Automation
- [ ] Implement TriggerWebhook
- [ ] Document webhook setup
- [ ] Test webhook integration

### Phase 5: Polish
- [ ] Add comprehensive examples
- [ ] Create troubleshooting guide
- [ ] Optimize performance
- [ ] Add metrics/monitoring
- [ ] Code review and refactoring

### Phase 6: Release
- [ ] Final testing
- [ ] Update README and documentation
- [ ] Create release notes
- [ ] Publish plugin
- [ ] Announce to community

---

## Timeline Estimate

| Phase | Estimated Duration |
|-------|-------------------|
| Phase 1: Foundation | 2-3 days |
| Phase 2: Read Operations | 3-4 days |
| Phase 3: Write Operations | 4-5 days |
| Phase 4: Automation | 2-3 days |
| Phase 5: Advanced (Optional) | 3-5 days |
| Testing & Documentation | 3-4 days |
| **Total** | **17-24 days** |

*Note: Timeline assumes one developer working full-time*

---

## Success Criteria

The plugin is considered complete when:
- ✅ All core CRUD operations are implemented and tested
- ✅ Authentication and error handling are robust
- ✅ Documentation is comprehensive with examples
- ✅ Integration tests pass against live Superhuman Docs API
- ✅ Code follows Kestra plugin conventions
- ✅ All tasks have proper logging and error messages
- ✅ Webhook automation triggering works reliably

---

## Support & Maintenance

### Known Limitations (from Superhuman Docs API)
- Cannot create tables via API
- Comments are not accessible via API
- Views are read-only
- Rate limits are not publicly documented

### Future Enhancements
- Add support for Superhuman Docs Packs integration (if API becomes available)
- Implement comment operations (when API supports it)
- Add support for creating tables (if API adds this feature)
- Enhanced formula support
- Real-time data streaming (if webhooks expand)

---

For questions or contributions, refer to:
- [Superhuman Docs API Guide](./SUPERHUMAN_DOCS_API_GUIDE.md)
- [Quick Reference](./QUICK_REFERENCE.md)
- [Kestra Plugin Developer Guide](https://kestra.io/docs/plugin-developer-guide/)
