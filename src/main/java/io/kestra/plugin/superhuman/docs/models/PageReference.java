// ABOUTME: A reference to a page in a Superhuman Docs document, as embedded in other API objects.
// ABOUTME: Tables carry one as their parent: the page that contains them.
package io.kestra.plugin.superhuman.docs.models;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;
import lombok.Getter;
import lombok.extern.jackson.Jacksonized;

@Builder
@Getter
@Jacksonized
@JsonIgnoreProperties(ignoreUnknown = true)
public class PageReference {
    @Schema(
        title = "Page ID",
        description = "The unique identifier for this page"
    )
    @JsonProperty("id")
    private String id;

    @Schema(
        title = "Page Name",
        description = "The name of the page"
    )
    @JsonProperty("name")
    private String name;

    @Schema(
        title = "API Link",
        description = "The API URL for this page"
    )
    @JsonProperty("href")
    private String href;

    @Schema(
        title = "Page URL",
        description = "The browser URL for this page"
    )
    @JsonProperty("browserLink")
    private String browserLink;
}
