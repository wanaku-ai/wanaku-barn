package ai.wanaku.backend.api.v1.mcpservers.model;

import org.eclipse.microprofile.openapi.annotations.media.Schema;

/** An MCP server that Barn can add to the router as a forward. */
@Schema(name = "McpServer")
public class McpServer {
    @Schema(
            description = "Unique name. The router uses it as the forward name",
            required = true,
            pattern = "[A-Za-z0-9][A-Za-z0-9._-]{0,63}")
    public String name;

    @Schema(description = "HTTP or HTTPS address of the MCP endpoint", required = true)
    public String url;

    @Schema(description = "What the server provides", maxLength = 1024)
    public String description;

    @Schema(description = "Router namespace for the forward", defaultValue = "default", pattern = "[a-z0-9-]{1,63}")
    public String namespace;
}
