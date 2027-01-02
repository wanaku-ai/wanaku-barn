package ai.wanaku.backend.api.v1.mcpservers;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import java.util.List;
import ai.wanaku.backend.api.v1.mcpservers.model.McpServer;
import ai.wanaku.backend.api.v1.mcpservers.model.McpServerApplyResult;
import ai.wanaku.backend.audit.Audited;
import ai.wanaku.capabilities.sdk.api.types.WanakuResponse;

/** REST transport for the MCP server collection. */
@ApplicationScoped
public class McpServerResource implements McpServerService {
    @Inject
    McpServerBean bean;

    @Override
    public WanakuResponse<List<McpServer>> list() {
        return new WanakuResponse<>(bean.list());
    }

    @Override
    public WanakuResponse<McpServer> get(String name) {
        return new WanakuResponse<>(bean.get(name));
    }

    @Override
    @Audited(operation = "mcp_server.create", targetType = "mcp_server", targetField = "name")
    public WanakuResponse<McpServer> create(McpServer server) {
        return new WanakuResponse<>(bean.create(server));
    }

    @Override
    @Audited(operation = "mcp_server.update", targetType = "mcp_server")
    public WanakuResponse<McpServer> update(String name, McpServer server) {
        return new WanakuResponse<>(bean.update(name, server));
    }

    @Override
    @Audited(operation = "mcp_server.remove", targetType = "mcp_server")
    public WanakuResponse<Void> remove(String name) {
        bean.remove(name);
        return new WanakuResponse<>();
    }

    @Override
    @Audited(operation = "mcp_server.apply", targetType = "mcp_server")
    public WanakuResponse<McpServerApplyResult> apply(String name) {
        return new WanakuResponse<>(bean.apply(name));
    }
}
