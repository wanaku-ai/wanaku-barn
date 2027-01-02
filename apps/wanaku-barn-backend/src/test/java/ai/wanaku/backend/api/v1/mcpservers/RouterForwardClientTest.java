package ai.wanaku.backend.api.v1.mcpservers;

import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Optional;
import ai.wanaku.backend.WanakuRouterConfig;
import ai.wanaku.backend.api.v1.exceptions.InvalidPayloadException;
import ai.wanaku.backend.api.v1.mcpservers.model.McpServer;
import ai.wanaku.backend.api.v1.mcpservers.model.McpServerApplyResult;
import ai.wanaku.capabilities.sdk.api.exceptions.EntityAlreadyExistsException;
import ai.wanaku.capabilities.sdk.api.exceptions.ServiceUnavailableException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class RouterForwardClientTest {
    private final ObjectMapper mapper = new ObjectMapper();
    private final WanakuRouterConfig config = mock(WanakuRouterConfig.class);
    private final RouterForwardClient client = new RouterForwardClient();

    private HttpServer router;
    private volatile int status = 200;
    private volatile String response = "";
    private volatile long delayMillis;
    private volatile String requestLine;
    private volatile String requestBody;
    private volatile String authorization;

    @BeforeEach
    void startRouter() throws IOException {
        router = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        router.createContext("/", exchange -> {
            requestLine = exchange.getRequestMethod() + " " + exchange.getRequestURI();
            authorization = exchange.getRequestHeaders().getFirst("Authorization");
            requestBody = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            try {
                Thread.sleep(delayMillis);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            byte[] bytes = response.getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(status, bytes.length == 0 ? -1 : bytes.length);
            exchange.getResponseBody().write(bytes);
            exchange.close();
        });
        router.start();
        client.config = config;
        client.mapper = mapper;
        when(config.url())
                .thenReturn(
                        Optional.of("http://127.0.0.1:" + router.getAddress().getPort() + "/"));
        when(config.token()).thenReturn(Optional.empty());
        when(config.timeout()).thenReturn(Duration.ofSeconds(15));
    }

    @AfterEach
    void stopRouter() {
        router.stop(0);
    }

    @Test
    void createsTheForwardAndReportsWhatTheRouterDiscovered() throws IOException {
        when(config.token()).thenReturn(Optional.of("secret"));
        response =
                """
                {"data":{"forward":{"name":"weather","available":true},"tools_discovered":3,\
                "resources_discovered":2,"prompts_discovered":1},"error":null}""";

        McpServerApplyResult result = client.add(server());

        assertThat(requestLine).isEqualTo("POST /api/v1/forwards");
        assertThat(authorization).isEqualTo("Bearer secret");
        JsonNode sent = mapper.readTree(requestBody);
        assertThat(sent)
                .isEqualTo(mapper.readTree(
                        "{\"name\":\"weather\",\"address\":\"http://weather:8080/mcp\",\"namespace\":\"default\"}"));
        assertThat(result.name).isEqualTo("weather");
        assertThat(result.available).isTrue();
        assertThat(result.statusMessage).isNull();
        assertThat(result.toolsDiscovered).isEqualTo(3);
        assertThat(result.resourcesDiscovered).isEqualTo(2);
        assertThat(result.promptsDiscovered).isEqualTo(1);
    }

    @Test
    void reportsAServerThatTheRouterCannotReach() {
        response =
                """
                {"data":{"forward":{"name":"weather","available":false,"statusMessage":"connection refused"},\
                "tools_discovered":0,"resources_discovered":0,"prompts_discovered":0},"error":null}""";

        McpServerApplyResult result = client.add(server());

        assertThat(authorization).isNull();
        assertThat(result.available).isFalse();
        assertThat(result.statusMessage).isEqualTo("connection refused");
    }

    @Test
    void reportsAnExistingForwardAsAConflict() {
        status = 409;
        response = "{\"data\":null,\"error\":\"forward already exists: weather\"}";

        assertThatThrownBy(() -> client.add(server()))
                .isInstanceOf(EntityAlreadyExistsException.class)
                .hasMessageContaining("forward already exists: weather");
    }

    @Test
    void reportsWhyTheRouterRejectedTheServer() {
        status = 400;
        response = "{\"data\":null,\"error\":\"bad namespace\"}";

        assertThatThrownBy(() -> client.add(server()))
                .isInstanceOf(InvalidPayloadException.class)
                .hasMessageContaining("bad namespace");

        response = "{\"data\":null,\"error\":{\"message\":\"bad address\"}}";
        assertThatThrownBy(() -> client.add(server()))
                .isInstanceOf(InvalidPayloadException.class)
                .hasMessageContaining("bad address");
    }

    @Test
    void reportsOtherRouterFailuresWithoutTheirContent() {
        status = 401;
        response = "<html>login page</html>";
        assertUnavailable("The router returned HTTP 401");

        status = 200;
        assertUnavailable("The router returned an unexpected response");
        response = "";
        assertUnavailable("The router returned an unexpected response");
    }

    @Test
    void reportsARouterThatDoesNotAnswerInTime() {
        when(config.timeout()).thenReturn(Duration.ofMillis(200));
        delayMillis = 1000;
        assertUnavailable("The router did not answer in time. It can still add the MCP server");
    }

    @Test
    void reportsARouterThatStallsAfterTheResponseHeaders() throws Exception {
        when(config.timeout()).thenReturn(Duration.ofMillis(500));
        try (ServerSocket socket = rawRouter("HTTP/1.1 200 OK\r\nContent-Length: 10\r\n\r\n{", 5000)) {
            assertUnavailable("The router did not answer in time. It can still add the MCP server");
        }
    }

    @Test
    void reportsAConnectionThatBreaksAfterTheRequest() throws Exception {
        try (ServerSocket socket = rawRouter("", 0)) {
            assertUnavailable("The connection to the router failed. The router can still add the MCP server");
        }
    }

    /** Sends a partial response, keeps the connection open for some time, then closes it. */
    private ServerSocket rawRouter(String partialResponse, long openMillis) throws IOException {
        ServerSocket socket = new ServerSocket(0, 1, InetAddress.getByName("127.0.0.1"));
        when(config.url()).thenReturn(Optional.of("http://127.0.0.1:" + socket.getLocalPort()));
        Thread thread = new Thread(() -> {
            try (Socket connection = socket.accept()) {
                connection.getInputStream().read(new byte[8192]);
                connection.getOutputStream().write(partialResponse.getBytes(StandardCharsets.UTF_8));
                connection.getOutputStream().flush();
                Thread.sleep(openMillis);
            } catch (IOException | InterruptedException e) {
                // The test ended
            }
        });
        thread.setDaemon(true);
        thread.start();
        return socket;
    }

    @Test
    void reportsAnUnreachableRouter() {
        router.stop(0);
        assertUnavailable("Barn cannot connect to the router");
    }

    @Test
    void reportsMissingOrInvalidConfigurationWithoutTheToken() {
        when(config.url()).thenReturn(Optional.empty());
        assertUnavailable("The router is not configured. Set wanaku.router.url");

        String invalid = "The router configuration is not valid. Check wanaku.router.url and wanaku.router.token";
        when(config.url()).thenReturn(Optional.of("localhost:8080"));
        assertUnavailable(invalid);

        when(config.url()).thenReturn(Optional.of("http://localhost:8080"));
        when(config.token()).thenReturn(Optional.of("secret\n"));
        assertThatThrownBy(() -> client.add(server()))
                .isInstanceOf(ServiceUnavailableException.class)
                .hasMessage(invalid)
                .hasNoCause();
    }

    private void assertUnavailable(String message) {
        assertThatThrownBy(() -> client.add(server()))
                .isInstanceOf(ServiceUnavailableException.class)
                .hasMessage(message);
    }

    private static McpServer server() {
        McpServer server = new McpServer();
        server.name = "weather";
        server.url = "http://weather:8080/mcp";
        server.description = "Not sent to the router";
        server.namespace = "default";
        return server;
    }
}
