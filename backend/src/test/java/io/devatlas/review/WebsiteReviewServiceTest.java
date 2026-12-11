package io.devatlas.review;

import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.LinkedBlockingQueue;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class WebsiteReviewServiceTest {
    private final JsonMapper json = new JsonMapper();
    private final List<JsonNode> requests = new CopyOnWriteArrayList<>();
    private final LinkedBlockingQueue<String> responses = new LinkedBlockingQueue<>();
    private HttpServer server;
    private WebsiteReviewService service;

    @BeforeEach
    void startProvider() throws Exception {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/v1/chat/completions", exchange -> {
            try (exchange) {
                requests.add(json.readTree(exchange.getRequestBody().readAllBytes()));
                var content = responses.remove();
                byte[] body = json.writeValueAsString(Map.of("choices", List.of(Map.of(
                    "finish_reason", "stop", "message", Map.of("content", content))))).getBytes(StandardCharsets.UTF_8);
                exchange.sendResponseHeaders(200, body.length);
                exchange.getResponseBody().write(body);
            }
        });
        server.start();
        service = new WebsiteReviewService(json,
            "http://127.0.0.1:" + server.getAddress().getPort() + "/v1/chat/completions", "test", "", 2);
    }

    @AfterEach
    void stopProvider() {
        if (service != null) service.close();
        if (server != null) server.stop(0);
    }

    @Test
    void cachesTheReportAndAnswersUsingOnlyItsText() {
        responses.add(reportWithHeight(0.2));
        responses.add("{\"answer\":\"Clarify the heading before editing its surrounding text.\"}");
        var id = UUID.randomUUID();
        var report = service.review(id, () -> new byte[] {1, 2, 3});
        assertThat(report.findings().getFirst().region().height()).isEqualTo(0.2);
        assertThat(service.review(id, () -> { throw new AssertionError("Cached review must reuse the report"); })).isEqualTo(report);
        assertThat(service.followUp(id, "What first?").answer()).contains("heading");
        assertThat(requests).hasSize(2);
        assertThat(requests.getFirst().path("messages").path(1).path("content").path(1)
            .path("image_url").path("url").asText()).isEqualTo("data:image/png;base64,AQID");
        var followUp = requests.getLast().path("messages").path(1).path("content").asText();
        assertThat(followUp).contains("What first?", "Clarify the heading").doesNotContain("data:image/");
        assertThatThrownBy(() -> service.followUp(id, "Can you say more?"))
            .isInstanceOfSatisfying(ResponseStatusException.class,
                exception -> assertThat(exception.getStatusCode().value()).isEqualTo(429));
    }

    @Test
    void rejectsAnInvalidRegionAndSkipsAnOversizedImage() {
        responses.add(reportWithHeight(2));
        assertThatThrownBy(() -> service.review(UUID.randomUUID(), () -> new byte[] {1}))
            .isInstanceOfSatisfying(ResponseStatusException.class,
                exception -> assertThat(exception.getStatusCode().value()).isEqualTo(502));
        assertThatThrownBy(() -> service.review(UUID.randomUUID(), () -> new byte[5 * 1024 * 1024 + 1]))
            .isInstanceOfSatisfying(ResponseStatusException.class,
                exception -> assertThat(exception.getStatusCode().value()).isEqualTo(413));
        assertThat(requests).hasSize(1);
    }

    private static String reportWithHeight(double height) {
        return """
            {"summary":"The header can be made more specific.","findings":[{
                "title":"Clarify the heading","priority":"medium","observation":"The heading is generic.",
                "evidence":"The headline says Welcome.","recommendation":"Describe the page's purpose.",
                "region":{"x":0.1,"y":0.3,"width":0.3,"height":%s}
            }],"limitations":["Search indexing was not measured."]}
            """.formatted(height);
    }
}
