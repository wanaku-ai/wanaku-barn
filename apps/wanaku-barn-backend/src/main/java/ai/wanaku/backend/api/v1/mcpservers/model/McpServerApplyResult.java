package ai.wanaku.backend.api.v1.mcpservers.model;

import org.eclipse.microprofile.openapi.annotations.media.Schema;

/** What the router reported after it stored the forward. */
@Schema(name = "McpServerApplyResult")
public class McpServerApplyResult {
    @Schema(description = "Forward name")
    public String name;

    @Schema(description = "Whether the router reached the MCP server. The router keeps the forward in both cases")
    public boolean available;

    @Schema(description = "Why the router could not reach the MCP server")
    public String statusMessage;

    public int toolsDiscovered;
    public int resourcesDiscovered;
    public int promptsDiscovered;
}
