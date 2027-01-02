package ai.wanaku.backend.api.v1.mcpservers;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.util.Map;
import org.jboss.logging.Logger;
import ai.wanaku.backend.WanakuRouterConfig;
import ai.wanaku.backend.api.v1.exceptions.InvalidPayloadException;
import ai.wanaku.backend.api.v1.mcpservers.model.McpServer;
import ai.wanaku.backend.api.v1.mcpservers.model.McpServerApplyResult;
import ai.wanaku.capabilities.sdk.api.exceptions.EntityAlreadyExistsException;
import ai.wanaku.capabilities.sdk.api.exceptions.ServiceUnavailableException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

/** Adds forwards to the router through its management API. */
@ApplicationScoped
public class RouterForwardClient {
    private static final Logger LOG = Logger.getLogger(RouterForwardClient.class);

    @Inject
    WanakuRouterConfig config;

    @Inject
    ObjectMapper mapper;

    private final HttpClient client =
            HttpClient.newBuilder().followRedirects(HttpClient.Redirect.NEVER).build();

    /**
     * Creates a forward. Never replaces an existing one.
     *
     * @throws EntityAlreadyExistsException if the router has a forward with the same name
     * @throws InvalidPayloadException if the router rejects the forward
     * @throws ServiceUnavailableException if the router is not configured, unreachable or failed
     */
    public McpServerApplyResult add(McpServer server) {
        HttpResponse<String> response = send(server);
        JsonNode body = parse(response.body());
        return switch (response.statusCode()) {
            case 200 -> result(server, body.path("data"));
            case 400 ->
                throw new InvalidPayloadException("The router rejected the MCP server: %s".formatted(error(body)));
            case 409 ->
                throw new EntityAlreadyExistsException(
                        "The router did not add the MCP server: %s".formatted(error(body)));
            default -> throw unavailable("The router returned HTTP %d".formatted(response.statusCode()), null);
        };
    }

    private HttpResponse<String> send(McpServer server) {
        String url = config.url()
                .orElseThrow(() -> unavailable("The router is not configured. Set wanaku.router.url", null));
        try {
            HttpRequest.Builder request = HttpRequest.newBuilder(
                            URI.create(url.replaceAll("/+$", "") + "/api/v1/forwards"))
                    .timeout(config.timeout())
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(mapper.writeValueAsString(
                            Map.of("name", server.name, "address", server.url, "namespace", server.namespace))));
            config.token().ifPresent(token -> request.header("Authorization", "Bearer " + token));
            return client.send(request.build(), HttpResponse.BodyHandlers.ofString());
        } catch (IllegalArgumentException e) {
            // The cause can quote the token
            throw unavailable(
                    "The router configuration is not valid. Check wanaku.router.url and wanaku.router.token", null);
        } catch (HttpTimeoutException e) {
            throw unavailable("The router did not answer in time. It can still add the MCP server", e);
        } catch (IOException e) {
            throw unavailable("Barn cannot connect to the router", e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw unavailable("The request to the router was interrupted", e);
        }
    }

    private static McpServerApplyResult result(McpServer server, JsonNode data) {
        JsonNode available = data.path("forward").path("available");
        if (!available.isBoolean()) {
            throw unavailable("The router returned an unexpected response", null);
        }
        McpServerApplyResult result = new McpServerApplyResult();
        result.name = server.name;
        result.available = available.booleanValue();
        result.statusMessage = data.path("forward").path("statusMessage").textValue();
        result.toolsDiscovered = data.path("tools_discovered").intValue();
        result.resourcesDiscovered = data.path("resources_discovered").intValue();
        result.promptsDiscovered = data.path("prompts_discovered").intValue();
        return result;
    }

    private JsonNode parse(String body) {
        try {
            return mapper.readTree(body);
        } catch (IOException e) {
            LOG.debug("The router response is not JSON", e);
            return mapper.missingNode();
        }
    }

    private static String error(JsonNode body) {
        return body.path("error").asText("no reason given");
    }

    private static ServiceUnavailableException unavailable(String message, Exception cause) {
        return new ServiceUnavailableException(message, cause);
    }
}
