package ai.wanaku.backend.api.v1.mcpservers;

import jakarta.inject.Inject;

import java.util.HashMap;
import java.util.Map;
import io.quarkus.test.InjectMock;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.response.ValidatableResponse;
import ai.wanaku.backend.api.v1.mcpservers.model.McpServerApplyResult;
import ai.wanaku.backend.core.persistence.api.DataStoreRepository;
import ai.wanaku.capabilities.sdk.api.exceptions.EntityAlreadyExistsException;
import ai.wanaku.capabilities.sdk.api.exceptions.ServiceUnavailableException;
import ai.wanaku.capabilities.sdk.api.types.DataStore;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verifyNoInteractions;

@QuarkusTest
class McpServerResourceTest {
    private static final String API = "/api/v1/mcp-servers";
    private static final String NAME = "rest-weather";
    private static final String ID = "mcp-server-" + NAME;

    @Inject
    DataStoreRepository repository;

    @InjectMock
    RouterForwardClient router;

    @AfterEach
    void removeServer() {
        repository.deleteById(ID);
    }

    @Test
    void managesServersWithoutCallingTheRouter() {
        create(server())
                .statusCode(200)
                .body("data.name", equalTo(NAME))
                .body("data.url", equalTo("http://weather:8080/mcp"))
                .body("data.description", equalTo("Forecasts"))
                .body("data.namespace", equalTo("default"));
        given().get(API + "/" + NAME).then().statusCode(200).body("data.description", equalTo("Forecasts"));
        given().get(API).then().statusCode(200).body("data.name", hasItem(NAME));
        create(server()).statusCode(409);

        Map<String, String> changed = server();
        changed.put("url", "https://weather.example/mcp");
        changed.put("namespace", "sales");
        update(NAME, changed).statusCode(200);
        given().get(API + "/" + NAME)
                .then()
                .statusCode(200)
                .body("data.url", equalTo("https://weather.example/mcp"))
                .body("data.namespace", equalTo("sales"));
        changed.put("name", "other-name");
        update(NAME, changed).statusCode(422);

        given().delete(API + "/" + NAME).then().statusCode(200);
        given().get(API).then().statusCode(200).body("data.name", not(hasItem(NAME)));
        verifyNoInteractions(router);
    }

    @Test
    void returnsNotFoundForAnUnknownServer() {
        given().get(API + "/" + NAME).then().statusCode(404);
        update(NAME, server()).statusCode(404);
        given().delete(API + "/" + NAME).then().statusCode(404);
        given().contentType("application/json")
                .post(API + "/" + NAME + "/apply")
                .then()
                .statusCode(404);
        verifyNoInteractions(router);
    }

    @ParameterizedTest
    @CsvSource(
            nullValues = "null",
            value = {
                "name, null",
                "name, a/b",
                "name, -weather",
                "url, null",
                "url, weather:8080/mcp",
                "url, ftp://weather/mcp",
                "url, http:///mcp",
                "url, http://:8080/mcp",
                "url, http://weather:80a/mcp",
                "url, http://weather:8080:90/mcp",
                "url, http://user:password@weather/mcp",
                "url, http://not a url",
                "namespace, Sales_Team"
            })
    void rejectsInvalidServers(String field, String value) {
        Map<String, String> server = server();
        server.put(field, value);
        create(server).statusCode(422).body("error.message", containsString(field.equals("url") ? "URL" : field));
    }

    @ParameterizedTest
    @ValueSource(strings = {"http://weather_mcp:8080/mcp", "http://[::1]:8080/mcp", "HTTPS://weather.example"})
    void acceptsValidAddresses(String url) {
        Map<String, String> server = server();
        server.put("url", url);
        create(server).statusCode(200).body("data.url", equalTo(url));
    }

    @Test
    void reportsTheOutcomeOfApply() {
        create(server()).statusCode(200);
        McpServerApplyResult result = new McpServerApplyResult();
        result.name = NAME;
        result.statusMessage = "connection refused";
        doReturn(result)
                .when(router)
                .add(argThat(server -> server != null && "http://weather:8080/mcp".equals(server.url)));
        apply().statusCode(200)
                .body("data.available", equalTo(false))
                .body("data.statusMessage", equalTo("connection refused"));

        doThrow(new EntityAlreadyExistsException("forward already exists"))
                .when(router)
                .add(any());
        apply().statusCode(409).body("error.message", equalTo("forward already exists"));

        doThrow(new ServiceUnavailableException("Barn cannot connect to the router", false))
                .when(router)
                .add(any());
        apply().statusCode(502).body("error.message", equalTo("Barn cannot connect to the router"));
    }

    @Test
    void auditsApply() {
        create(server()).statusCode(200);
        doReturn(new McpServerApplyResult()).when(router).add(any());
        apply().statusCode(200);
        given().queryParam("operation", "mcp_server.apply")
                .get("/api/v1/audit/events")
                .then()
                .statusCode(200)
                .body(containsString(NAME));
    }

    @Test
    void dataStoreApiCannotChangeServers() {
        create(server()).statusCode(200);
        Map<String, Object> record = Map.of("id", ID, "name", ID, "data", "{}");

        given().contentType("application/json")
                .body(record)
                .put("/api/v1/data-store")
                .then()
                .statusCode(409);
        given().delete("/api/v1/data-store/" + ID).then().statusCode(409);
        given().queryParam("name", ID).delete("/api/v1/data-store").then().statusCode(409);
        given().queryParam("labelExpression", "wanaku.type=mcp-server")
                .delete("/api/v1/data-store/labels")
                .then()
                .statusCode(409);

        given().get(API + "/" + NAME).then().statusCode(200).body("data.url", equalTo("http://weather:8080/mcp"));
    }

    @Test
    void dataStoreUploadsCannotTakeTheIdOrNameOfAServer() {
        given().contentType("application/json")
                .body(Map.of("id", ID, "name", "notes", "data", "e30="))
                .post("/api/v1/data-store")
                .then()
                .statusCode(409);
        given().contentType("application/json")
                .body(Map.of("name", ID, "data", "e30="))
                .post("/api/v1/data-store")
                .then()
                .statusCode(409);
        create(server()).statusCode(200);
    }

    @Test
    void olderUploadsWithAReservedNameCanBeRenamedAndDeleted() {
        DataStore upload = new DataStore();
        upload.setId("older-upload");
        upload.setName(ID);
        upload.setData("e30=");
        repository.create(upload);
        try {
            given().contentType("application/json")
                    .body(Map.of("id", "older-upload", "name", "renamed-upload", "data", "e30="))
                    .put("/api/v1/data-store")
                    .then()
                    .statusCode(200);
            create(server()).statusCode(200);
            given().delete("/api/v1/data-store/older-upload").then().statusCode(200);
        } finally {
            repository.deleteById("older-upload");
        }
    }

    private static Map<String, String> server() {
        Map<String, String> server = new HashMap<>();
        server.put("name", NAME);
        server.put("url", "http://weather:8080/mcp");
        server.put("description", "Forecasts");
        return server;
    }

    private static ValidatableResponse create(Map<String, String> server) {
        return given().contentType("application/json").body(server).post(API).then();
    }

    private static ValidatableResponse update(String name, Map<String, String> server) {
        return given().contentType("application/json")
                .body(server)
                .put(API + "/" + name)
                .then();
    }

    private static ValidatableResponse apply() {
        return given().contentType("application/json")
                .post(API + "/" + NAME + "/apply")
                .then();
    }
}
