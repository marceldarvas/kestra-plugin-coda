package io.kestra.plugin.superhuman.docs.models;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;
import lombok.Getter;
import lombok.extern.jackson.Jacksonized;

/**
 * Represents a table in a Superhuman Docs document.
 */
@Builder
@Getter
@Jacksonized
@JsonIgnoreProperties(ignoreUnknown = true)
public class Table {
    @Schema(
        title = "Table ID",
        description = "The unique identifier for this table"
    )
    @JsonProperty("id")
    private String id;

    @Schema(
        title = "Table Type",
        description = "The API object type, always table"
    )
    @JsonProperty("type")
    private String type;

    @Schema(
        title = "Table Kind",
        description = "Whether this is a table, a view of another table, or a database"
    )
    @JsonProperty("tableType")
    private String tableType;

    @Schema(
        title = "Table Name",
        description = "The name of the table"
    )
    @JsonProperty("name")
    private String name;

    @Schema(
        title = "Parent Page",
        description = "The page that contains this table"
    )
    @JsonProperty("parent")
    private PageReference parent;

    @Schema(
        title = "API Link",
        description = "The API URL for this table"
    )
    @JsonProperty("href")
    private String href;

    @Schema(
        title = "Table URL",
        description = "The browser URL for this table"
    )
    @JsonProperty("browserLink")
    private String browserLink;

    @Schema(
        title = "Created At",
        description = "Timestamp when the table was created"
    )
    @JsonProperty("createdAt")
    private String createdAt;

    @Schema(
        title = "Updated At",
        description = "Timestamp when the table was last updated"
    )
    @JsonProperty("updatedAt")
    private String updatedAt;
}
