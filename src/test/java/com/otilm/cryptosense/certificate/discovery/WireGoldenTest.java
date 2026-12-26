package com.otilm.cryptosense.certificate.discovery;

import com.github.tomakehurst.wiremock.WireMockServer;
import com.github.tomakehurst.wiremock.client.ResponseDefinitionBuilder;
import com.github.tomakehurst.wiremock.core.WireMockConfiguration;
import com.github.tomakehurst.wiremock.matching.RequestPatternBuilder;
import com.otilm.api.model.core.discovery.DiscoveryStatus;
import com.otilm.cryptosense.certificate.discovery.dao.Certificate;
import com.otilm.cryptosense.certificate.discovery.dao.DiscoveryHistory;
import com.otilm.cryptosense.certificate.discovery.repository.CertificateRepository;
import com.otilm.cryptosense.certificate.discovery.repository.DiscoveryHistoryRepository;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.regex.Pattern;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.skyscreamer.jsonassert.JSONAssert;
import org.skyscreamer.jsonassert.JSONCompareMode;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import static com.github.tomakehurst.wiremock.client.WireMock.anyRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.anyUrl;
import static com.github.tomakehurst.wiremock.client.WireMock.containing;
import static com.github.tomakehurst.wiremock.client.WireMock.equalTo;
import static com.github.tomakehurst.wiremock.client.WireMock.okJson;
import static com.github.tomakehurst.wiremock.client.WireMock.post;
import static com.github.tomakehurst.wiremock.client.WireMock.postRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.serverError;
import static com.github.tomakehurst.wiremock.client.WireMock.urlEqualTo;
import static org.awaitility.Awaitility.await;
import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Holds the REST JSON exchanged with the platform to goldens recorded from release 1.4.1: a field may be added, but
 * none may be lost or change its value. The one exception is {@code analyzerCertificateId}, which held the URL of the
 * certificate in 1.4.1 and now holds its ID. Runs the shipped configuration on a PostgreSQL database that only the
 * Flyway migrations create, with a stand-in that answers for the Cryptosense Analyzer.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "spring.config.location=file:src/main/resources/application.yml")
@Testcontainers(disabledWithoutDocker = true)
class WireGoldenTest {

    private static final String API_KEY = "test-api-key";
    private static final String PROJECT = "{\"id\":\"UHJvamVjdDo4MDc=\",\"name\":\"Java Demo\"}";
    private static final String REPORT = "{\"id\":\"UmVwb3J0OjU3MzE=\",\"name\":\"Report 1\",\"__typename\":\"ReportDone\"}";
    private static final String ALL = "{\"id\":\"ALL\",\"name\":\"ALL\"}";
    private static final Pattern RANDOM_UUID = Pattern
            .compile("[0-9a-f]{8}-[0-9a-f]{4}-4[0-9a-f]{3}-[0-9a-f]{4}-[0-9a-f]{12}");
    private static final WireMockServer ANALYZER = new WireMockServer(WireMockConfiguration.options().dynamicPort());

    @Container
    private static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:15-alpine");

    private final HttpClient http = HttpClient.newHttpClient();

    @Value("${local.server.port}")
    private int port;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private DiscoveryHistoryRepository historyRepository;

    @Autowired
    private CertificateRepository certificateRepository;

    @DynamicPropertySource
    static void databaseAndAnalyzer(DynamicPropertyRegistry registry) {
        ANALYZER.start();
        registry.add("ANALYZER_ALLOWED_URLS", () -> "https://analyzer.example.com/api/v2, " + analyzerUrl() + ",");
        registry.add("JDBC_URL", POSTGRES::getJdbcUrl);
        registry.add("JDBC_USERNAME", POSTGRES::getUsername);
        registry.add("JDBC_PASSWORD", POSTGRES::getPassword);
    }

    @AfterAll
    static void stopAnalyzer() {
        ANALYZER.stop();
    }

    @BeforeEach
    void answerForAnalyzer() throws IOException {
        ANALYZER.resetAll();
        analyzerAnswers("organization", okJson(resource("analyzer/projects.json")));
        analyzerAnswers("reports {", okJson(resource("analyzer/reports.json")));
        analyzerAnswers("certificates {", okJson(resource("analyzer/certificates.json")));
    }

    /** Flyway refuses to start on an existing database when a checksum differs from the one release 1.4.1 stored. */
    @Test
    void migratesTheDatabaseAtStartupWithTheChecksumsOfRelease141() {
        assertEquals(List.of("202201040911 1241116480", "202211111930 123"),
                jdbc
                        .queryForList("select version || ' ' || checksum from cryptosense.cryptosense_schema_history"
                                + " where success and version is not null order by version", String.class));
    }

    @Test
    void infoAndHealth() throws Exception {
        assertGolden("info", get("/v1"));
        assertGolden("health", get("/v1/health"));
    }

    @Test
    void attributes() throws Exception {
        String attributes = "/v1/discoveryProvider/Cryptosense/attributes";
        assertGolden("attributes", get(attributes));
        assertEquals(200, send(attributes + "/validate",
                discoveryAttributes("https://analyzer.example.com/api/v2", PROJECT, REPORT)).statusCode());
        assertGolden("attributes-invalid", send(attributes + "/validate", "[]"));
        assertEquals(400, send(attributes + "/validate", "{").statusCode());
    }

    @Test
    void callbacks() throws Exception {
        String request = "{\"apiUrl\":\"%s\",\"credentialKind\":%s}".formatted(analyzerUrl(), credential());
        assertGolden("projects", send("/v1/discoveryProvider/listAvailableProjects", request));
        assertGolden("reports", send("/v1/discoveryProvider/listAvailableReports/UHJvamVjdDo4MDc=", request));
        assertGolden("reports-all", send("/v1/discoveryProvider/listAvailableReports/ALL", request));
        assertGolden("certificates", send("/v1/discoveryProvider/listCertificates/UmVwb3J0OjU3MzE=", request));
        assertGolden("projects-no-credential",
                send("/v1/discoveryProvider/listAvailableProjects", "{\"apiUrl\":\"%s\"}".formatted(analyzerUrl())));
    }

    @Test
    void callbacksWithoutAnalyzerData() throws Exception {
        for (String query : List.of("organization", "reports {", "certificates {")) {
            analyzerAnswers(query, okJson("{\"errors\":[{\"message\":\"refused\"}]}"));
        }
        String request = "{\"apiUrl\":\"%s\",\"credentialKind\":%s}".formatted(analyzerUrl(), credential());
        for (String callback : List.of("listAvailableProjects", "listAvailableReports/x", "listCertificates/x")) {
            HttpResponse<String> response = send("/v1/discoveryProvider/" + callback, request);
            assertEquals(200, response.statusCode());
            assertEquals("[]", response.body());
        }
    }

    /** The API key must not leave for an address that the operator did not allow. */
    @Test
    void refusesAnAnalyzerUrlThatIsNotAllowed() throws Exception {
        String refused = analyzerUrl() + "/other";
        String callback = "{\"apiUrl\":\"%s\",\"credentialKind\":%s}".formatted(refused, credential());
        String discovery = "{\"name\":\"wire-refused\",\"kind\":\"Cryptosense\",\"attributes\":%s}";
        long discoveries = historyRepository.count();

        for (HttpResponse<String> response : List
                .of(send("/v1/discoveryProvider/listAvailableProjects", callback),
                        send("/v1/discoveryProvider/listAvailableReports/x", callback),
                        send("/v1/discoveryProvider/listCertificates/x", callback),
                        send("/v1/discoveryProvider/discover",
                                discovery.formatted(discoveryAttributes(refused, ALL, ALL))),
                        send("/v1/discoveryProvider/discover", discovery.formatted(discoveryAttributes("", ALL, ALL))),
                        send("/v1/discoveryProvider/discover", discovery.formatted("[]")))) {
            assertEquals(422, response.statusCode());
            assertEquals("[\"The Analyzer URL is not allowed. Add it to ANALYZER_ALLOWED_URLS.\"]", response.body());
        }
        assertEquals(discoveries, historyRepository.count());
        ANALYZER.verify(0, anyRequestedFor(anyUrl()));
    }

    @Test
    void discoveryOfOneReport() throws Exception {
        String discovery = discover("wire-one", PROJECT, REPORT);
        assertGolden("discovery-one", finished(discovery, "wire-one"));

        assertEquals(204, delete(discovery).statusCode());
        assertEquals(404, send(discovery, page("wire-one", 1)).statusCode());
        assertGolden("discovery-not-found",
                send("/v1/discoveryProvider/discover/00000000-0000-0000-0000-000000000000", page("wire-one", 1)));
    }

    @Test
    void discoveryOfAProjectPagesItsCertificates() throws Exception {
        String discovery = discover("wire-project", PROJECT, ALL);
        assertGolden("discovery-project", finished(discovery, "wire-project"));
        assertGolden("discovery-project-page-2", send(discovery, page("wire-project", 2)));
    }

    @Test
    void discoveryOfEveryProject() throws Exception {
        assertGolden("discovery-all", finished(discover("wire-all", ALL, ALL), "wire-all"));
        for (String project : List.of("UHJvamVjdDo4MDc=", "UHJvamVjdDo4MDg=")) {
            ANALYZER.verify(1, requestFor("reports {", project));
        }
        for (String report : List.of("UmVwb3J0OjU3MzE=", "UmVwb3J0OjU3MzI=")) {
            ANALYZER.verify(2, requestFor("certificates {", report));
        }
    }

    @Test
    void discoveryReportsWhyTheAnalyzerFailed() throws Exception {
        analyzerAnswers("certificates {", serverError());
        assertGolden("discovery-failed", finished(discover("wire-one", PROJECT, REPORT), "wire-one"));
        assertGolden("discovery-failed", finished(discover("wire-one", PROJECT, ALL), "wire-one"));
        assertGolden("discovery-failed", finished(discover("wire-one", ALL, ALL), "wire-one"));
    }

    @Test
    void readsMetadataStoredByRelease141() throws Exception {
        DiscoveryHistory history = new DiscoveryHistory();
        history.setUuid("8f3f7d5e-0f4b-4b83-9a53-4d1e5f0f0c11");
        history.setName("wire-stored");
        history.setStatus(DiscoveryStatus.COMPLETED);
        history.setMeta(resource("stored/history-meta.json"));
        historyRepository.save(history);
        Certificate certificate = new Certificate();
        certificate.setUuid("5b0c5a5e-55ea-4f8e-8d5a-0a4c8f1ad0ab");
        certificate.setDiscoveryId(history.getId());
        certificate.setBase64Content("stored");
        certificate.setMeta(resource("stored/certificate-meta.json"));
        certificateRepository.save(certificate);

        assertGolden("discovery-stored",
                send("/v1/discoveryProvider/discover/" + history.getUuid(), page("wire-stored", 1)));
    }

    private String discover(String name, String project, String report) throws Exception {
        HttpResponse<String> response = send("/v1/discoveryProvider/discover",
                "{\"name\":\"%s\",\"kind\":\"Cryptosense\",\"attributes\":%s}"
                        .formatted(name, discoveryAttributes(analyzerUrl(), project, report)));
        assertEquals(200, response.statusCode(), response.body());
        String uuid = historyRepository
                .findAll()
                .stream()
                .map(DiscoveryHistory::getUuid)
                .filter(response.body()::contains)
                .findFirst()
                .orElseThrow();
        return "/v1/discoveryProvider/discover/" + uuid;
    }

    private HttpResponse<String> finished(String discovery, String name) {
        return await()
                .atMost(Duration.ofSeconds(30))
                .until(() -> send(discovery, page(name, 1)), response -> !response.body().contains("\"inProgress\""));
    }

    private static String page(String name, int number) {
        return "{\"name\":\"%s\",\"kind\":\"Cryptosense\",\"pageNumber\":%d,\"itemsPerPage\":2}"
                .formatted(name, number);
    }

    /** The request attributes as the platform writes them. */
    private static String discoveryAttributes(String apiUrl, String project, String report) {
        return """
                [{"uuid":"1b6c48ad-c1c7-4c82-91ef-3e61bc9f52ac","name":"apiUrl","contentType":"string",
                  "content":[{"data":"%s"}],"version":"v2"},
                 {"uuid":"9379ca2c-aa51-42c8-8afd-2e2d16c99c56","name":"credentialKind","contentType":"string",
                  "content":[{"data":"ApiKey"}],"version":"v2"},
                 {"uuid":"9379ca2c-aa51-42c8-8afd-2a2d16c99c57","name":"apiKey","contentType":"credential",
                  "content":[{"reference":"analyzer","data":%s}],"version":"v2"},
                 {"uuid":"131f64b8-52e4-4cb8-b7de-63ca61c35209","name":"project","contentType":"object",
                  "content":[{"reference":"project","data":%s}],"version":"v2"},
                 {"uuid":"131f64b8-52e4-4db8-b7de-63ca61c35209","name":"report","contentType":"object",
                  "content":[{"reference":"report","data":%s}],"version":"v2"}]"""
                .formatted(apiUrl, credential(), project, report);
    }

    private static String credential() {
        return """
                {"uuid":"57fd083e-92c5-411c-964c-5b4e7fe35205","name":"analyzer","kind":"ApiKey",
                 "attributes":[{"version":2,"uuid":"aac5c2d5-5dc3-4ddb-9dfa-3d76b99135f8","name":"apiKey",
                  "type":"data","contentType":"secret","content":[{"data":{"secret":"%s"}}],
                  "properties":{"label":"API Key","visible":true,"required":true,"readOnly":false,"list":false,
                   "multiSelect":false}}]}""".formatted(API_KEY);
    }

    /** Answers with a delay, as a real Analyzer does, so a discovery outlasts the request that starts it. */
    private static void analyzerAnswers(String query, ResponseDefinitionBuilder answer) {
        ANALYZER
                .stubFor(post("/api/v2")
                        .withHeader("API-KEY", equalTo(API_KEY))
                        .withRequestBody(containing(query))
                        .willReturn(answer.withFixedDelay(200)));
    }

    private static RequestPatternBuilder requestFor(String query, String id) {
        return postRequestedFor(urlEqualTo("/api/v2"))
                .withRequestBody(containing(query))
                .withRequestBody(containing(id));
    }

    private static String analyzerUrl() {
        return "http://localhost:" + ANALYZER.port() + "/api/v2";
    }

    private static String resource(String name) throws IOException {
        return Files.readString(Path.of("src/test/resources", name));
    }

    private HttpResponse<String> get(String path) throws Exception {
        return exchange(HttpRequest.newBuilder(uri(path)).GET());
    }

    private HttpResponse<String> send(String path, String body) throws Exception {
        return exchange(HttpRequest
                .newBuilder(uri(path))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body)));
    }

    private HttpResponse<String> delete(String path) throws Exception {
        return exchange(HttpRequest.newBuilder(uri(path)).DELETE());
    }

    private HttpResponse<String> exchange(HttpRequest.Builder request) throws Exception {
        return http.send(request.build(), HttpResponse.BodyHandlers.ofString());
    }

    private URI uri(String path) {
        return URI.create("http://localhost:" + port + path);
    }

    private static void assertGolden(String name, HttpResponse<String> response) throws Exception {
        String actual = "{\"status\":%d,\"body\":%s}".formatted(response.statusCode(), stable(response.body()));
        JSONAssert.assertEquals(resource("wire/" + name + ".json"), actual, JSONCompareMode.LENIENT);
    }

    /** Replaces what differs from run to run: the stand-in's port and the UUIDs generated for a discovery. */
    private static String stable(String body) {
        String stable = body.replace("localhost:" + ANALYZER.port(), "localhost");
        return body.contains("\"certificateData\"") ? RANDOM_UUID.matcher(stable).replaceAll("generated") : stable;
    }
}
