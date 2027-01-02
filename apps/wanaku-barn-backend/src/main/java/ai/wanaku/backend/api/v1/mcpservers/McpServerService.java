package ai.wanaku.backend.api.v1.mcpservers;

import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.DELETE;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.PUT;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;

import java.util.List;
import org.eclipse.microprofile.openapi.annotations.Operation;
import org.eclipse.microprofile.openapi.annotations.responses.APIResponse;
import org.eclipse.microprofile.openapi.annotations.tags.Tag;
import ai.wanaku.backend.api.v1.mcpservers.model.McpServer;
import ai.wanaku.backend.api.v1.mcpservers.model.McpServerApplyResult;
import ai.wanaku.capabilities.sdk.api.types.WanakuResponse;

/** Contract for the MCP server collection. */
@Path("/api/v1/mcp-servers")
@Consumes(MediaType.APPLICATION_JSON)
@Produces(MediaType.APPLICATION_JSON)
@Tag(name = "MCP servers", description = "Manage a collection of MCP servers and add them to the router")
public interface McpServerService {
    /** Lists the stored servers, sorted by name. */
    @GET
    @Operation(summary = "List MCP servers")
    @APIResponse(responseCode = "200", description = "Operation completed")
    WanakuResponse<List<McpServer>> list();

    /** Reads one server. */
    @GET
    @Path("/{name}")
    @Operation(summary = "Get an MCP server")
    @APIResponse(responseCode = "200", description = "Operation completed")
    @APIResponse(responseCode = "404", description = "MCP server not found")
    WanakuResponse<McpServer> get(@PathParam("name") String name);

    /** Stores a new server. */
    @POST
    @Operation(summary = "Add an MCP server", description = "Store an MCP server. This does not change the router.")
    @APIResponse(responseCode = "200", description = "Operation completed")
    @APIResponse(responseCode = "409", description = "An MCP server with this name exists")
    @APIResponse(responseCode = "422", description = "Invalid MCP server")
    WanakuResponse<McpServer> create(McpServer server);

    /** Replaces a stored server. */
    @PUT
    @Path("/{name}")
    @Operation(
            summary = "Update an MCP server",
            description = "Replace a stored MCP server. The name cannot change. This does not change the router.")
    @APIResponse(responseCode = "200", description = "Operation completed")
    @APIResponse(responseCode = "404", description = "MCP server not found")
    @APIResponse(responseCode = "422", description = "Invalid MCP server")
    WanakuResponse<McpServer> update(@PathParam("name") String name, McpServer server);

    /** Removes a stored server. */
    @DELETE
    @Path("/{name}")
    @Operation(
            summary = "Remove an MCP server",
            description = "Remove a stored MCP server. This does not remove the forward from the router.")
    @APIResponse(responseCode = "200", description = "Operation completed")
    @APIResponse(responseCode = "404", description = "MCP server not found")
    WanakuResponse<Void> remove(@PathParam("name") String name);

    /** Adds a stored server to the router. */
    @POST
    @Path("/{name}/apply")
    @Operation(
            summary = "Add an MCP server to the router",
            description =
                    "Create a forward for the MCP server in the router. The router keeps the forward when it cannot reach the MCP server; the result then has available=false. An existing forward with the same name is not replaced.")
    @APIResponse(responseCode = "200", description = "The router stored the forward")
    @APIResponse(responseCode = "404", description = "MCP server not found")
    @APIResponse(responseCode = "409", description = "The router already has a forward with this name")
    @APIResponse(responseCode = "422", description = "The router rejected the MCP server")
    @APIResponse(responseCode = "502", description = "The router is not configured, unreachable or failed")
    WanakuResponse<McpServerApplyResult> apply(@PathParam("name") String name);
}
