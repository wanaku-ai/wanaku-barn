package ai.wanaku.backend.api.v1.mcpservers;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.ws.rs.NotFoundException;

import java.io.IOException;
import java.net.URI;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import ai.wanaku.backend.api.v1.exceptions.InvalidPayloadException;
import ai.wanaku.backend.api.v1.mcpservers.model.McpServer;
import ai.wanaku.backend.api.v1.mcpservers.model.McpServerApplyResult;
import ai.wanaku.backend.core.persistence.api.DataStoreRepository;
import ai.wanaku.capabilities.sdk.api.types.DataStore;
import ai.wanaku.core.util.StringHelper;
import com.fasterxml.jackson.databind.ObjectMapper;

/** Stores the MCP server collection as typed data store records. */
@ApplicationScoped
public class McpServerBean {
    public static final String TYPE = "mcp-server";
    private static final String PREFIX = TYPE + "-";

    @Inject
    DataStoreRepository repository;

    @Inject
    ObjectMapper mapper;

    @Inject
    RouterForwardClient router;

    public List<McpServer> list() {
        return repository.findByType(TYPE).stream()
                .map(this::decode)
                .sorted(Comparator.comparing(server -> server.name))
                .toList();
    }

    public McpServer get(String name) {
        DataStore data = repository.findById(PREFIX + name);
        if (data == null || data.getLabels() == null || !TYPE.equals(data.getLabelValue("wanaku.type"))) {
            throw new NotFoundException("MCP server not found");
        }
        return decode(data);
    }

    public McpServer create(McpServer server) {
        validate(server);
        repository.create(encode(server));
        return server;
    }

    public McpServer update(String name, McpServer server) {
        get(name);
        validate(server);
        if (!name.equals(server.name)) {
            throw new InvalidPayloadException("The name of an MCP server cannot change");
        }
        if (repository.update(PREFIX + name, encode(server), null) == null) {
            throw new NotFoundException("MCP server not found");
        }
        return server;
    }

    public void remove(String name) {
        get(name);
        repository.deleteById(PREFIX + name);
    }

    public McpServerApplyResult apply(String name) {
        return router.add(get(name));
    }

    private static void validate(McpServer server) {
        if (server == null) {
            throw new InvalidPayloadException("An MCP server is required");
        }
        if (server.name == null || !server.name.matches("[A-Za-z0-9][A-Za-z0-9._-]{0,63}")) {
            throw new InvalidPayloadException(
                    "The name must have 1 to 64 letters, digits, '.', '_' or '-', and start with a letter or digit");
        }
        if (!isHttpUrl(server.url)) {
            throw new InvalidPayloadException("The URL must be an http or https address without credentials");
        }
        if (server.description != null && server.description.length() > 1024) {
            throw new InvalidPayloadException("The description must have 1024 characters or fewer");
        }
        if (StringHelper.isBlank(server.namespace)) {
            server.namespace = "default";
        } else if (!server.namespace.matches("[a-z0-9-]{1,63}")) {
            throw new InvalidPayloadException("The namespace must have 1 to 63 lowercase letters, digits or '-'");
        }
    }

    private static boolean isHttpUrl(String value) {
        if (value == null) {
            return false;
        }
        try {
            URI uri = URI.create(value);
            return ("http".equalsIgnoreCase(uri.getScheme()) || "https".equalsIgnoreCase(uri.getScheme()))
                    && uri.getRawAuthority() != null
                    // URI.getHost() is null for host names with an underscore
                    && uri.getRawAuthority().matches("(\\[[^\\]@]+\\]|[^@:\\[\\]]+)(:\\d*)?");
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    private McpServer decode(DataStore data) {
        try {
            return mapper.readValue(data.getData(), McpServer.class);
        } catch (IOException e) {
            throw new IllegalStateException("Cannot read stored MCP server", e);
        }
    }

    private DataStore encode(McpServer server) {
        try {
            DataStore data = new DataStore();
            data.setId(PREFIX + server.name);
            data.setName(PREFIX + server.name);
            data.setLabels(Map.of("wanaku.type", TYPE));
            data.setData(mapper.writeValueAsString(server));
            return data;
        } catch (IOException e) {
            throw new IllegalStateException("Cannot encode MCP server", e);
        }
    }
}
