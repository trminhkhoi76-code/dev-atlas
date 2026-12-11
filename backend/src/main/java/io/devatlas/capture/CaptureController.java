package io.devatlas.capture;

import io.devatlas.review.WebsiteReviewService;
import java.io.IOException;
import java.net.URI;
import java.time.Duration;
import java.util.Arrays;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import jakarta.annotation.PreDestroy;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import software.amazon.awssdk.core.exception.SdkException;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.S3Object;
import software.amazon.awssdk.services.sqs.SqsClient;
import tools.jackson.databind.json.JsonMapper;

@RestController
@RequestMapping("/api/v1/captures")
@ConditionalOnProperty(name = "devatlas.capture.enabled", havingValue = "true")
final class CaptureController {
    private static final long MAX_PNG_BYTES = 20 * 1024 * 1024;
    private static final byte[] PNG_SIGNATURE = {(byte) 0x89, 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a};

    private final SqsClient sqs;
    private final S3Client s3;
    private final JsonMapper json;
    private final String queueUrl;
    private final String bucket;
    private final ObjectProvider<WebsiteReviewService> reviews;
    private final Set<String> allowedOrigins;
    private final boolean publicWeb;

    CaptureController(JsonMapper json, ObjectProvider<WebsiteReviewService> reviews,
                      @Value("${CAPTURE_QUEUE_URL}") String queueUrl,
                      @Value("${CAPTURE_BUCKET}") String bucket,
                      @Value("${CAPTURE_QUEUE_REGION}") String queueRegion,
                      @Value("${CAPTURE_S3_REGION}") String s3Region,
                      @Value("${CAPTURE_ALLOWED_ORIGINS:}") String origins,
                      @Value("${CAPTURE_PUBLIC_WEB:false}") boolean publicWeb) {
        this.json = json;
        this.reviews = reviews;
        this.queueUrl = queueUrl;
        this.bucket = bucket;
        this.publicWeb = publicWeb;
        this.allowedOrigins = Arrays.stream(origins.split(","))
            .map(String::strip).filter(origin -> !origin.isEmpty()).collect(Collectors.toUnmodifiableSet());
        if (!publicWeb && allowedOrigins.isEmpty()) {
            throw new IllegalArgumentException("CAPTURE_ALLOWED_ORIGINS must contain at least one HTTPS origin.");
        }
        this.sqs = SqsClient.builder().region(Region.of(queueRegion))
            .overrideConfiguration(config -> config.apiCallTimeout(Duration.ofSeconds(8))).build();
        this.s3 = S3Client.builder().region(Region.of(s3Region))
            .overrideConfiguration(config -> config.apiCallTimeout(Duration.ofSeconds(12))).build();
    }

    @PostMapping(path = "/{jobId}/review", consumes = MediaType.APPLICATION_JSON_VALUE)
    ResponseEntity<WebsiteReviewService.Report> review(@PathVariable UUID jobId) {
        var report = reviewService().review(jobId, () -> {
            var screenshot = image(jobId);
            if (screenshot.getStatusCode() != HttpStatus.OK || screenshot.getBody() == null) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "A completed screenshot is required.");
            }
            return screenshot.getBody();
        });
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(report);
    }

    @PostMapping(path = "/{jobId}/review/follow-up", consumes = MediaType.APPLICATION_JSON_VALUE)
    ResponseEntity<WebsiteReviewService.Answer> followUp(@PathVariable UUID jobId, HttpServletRequest request) throws IOException {
        var service = reviewService();
        byte[] input = request.getInputStream().readNBytes(4097);
        if (input.length > 4096) {
            throw new ResponseStatusException(HttpStatus.PAYLOAD_TOO_LARGE, "Question exceeds the request limit.");
        }
        ReviewQuestion question;
        try {
            question = json.readValue(input, ReviewQuestion.class);
        } catch (tools.jackson.core.JacksonException exception) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Enter a question.");
        }
        var answer = service.followUp(jobId, question == null ? null : question.question());
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(answer);
    }

    private WebsiteReviewService reviewService() {
        var service = reviews.getIfAvailable();
        if (service == null) throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "AI review is disabled.");
        return service;
    }

    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    ResponseEntity<CaptureAccepted> submit(@RequestBody CaptureRequest request) {
        String url = validatedUrl(request == null ? null : request.url());
        UUID jobId = UUID.randomUUID();
        String body = json.writeValueAsString(new CaptureJob(jobId.toString(), url, 1280, 720, 1));
        try {
            sqs.sendMessage(message -> message.queueUrl(queueUrl).messageBody(body));
        } catch (SdkException exception) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Could not enqueue the capture.", exception);
        }
        return ResponseEntity.accepted().body(new CaptureAccepted(jobId));
    }

    @GetMapping("/{jobId}/image")
    ResponseEntity<byte[]> image(@PathVariable UUID jobId) {
        String prefix = "captures/" + jobId + "-";
        try {
            var found = s3.listObjectsV2(list -> list.bucket(bucket).prefix(prefix).maxKeys(3));
            if (found.contents().isEmpty()) return ResponseEntity.noContent().build();
            if (Boolean.TRUE.equals(found.isTruncated()) || found.contents().size() > 2) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Multiple artifacts match this capture.");
            }
            S3Object result = null;
            String digest = null;
            for (S3Object artifact : found.contents()) {
                String suffix = artifact.key().substring(prefix.length());
                if (!suffix.matches("[0-9a-f]{64}\\.(png|failed)")) {
                    throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Invalid screenshot artifact.");
                }
                String artifactDigest = suffix.substring(0, 64);
                if (digest != null && !digest.equals(artifactDigest)) {
                    throw new ResponseStatusException(HttpStatus.CONFLICT, "Multiple artifacts match this capture.");
                }
                digest = artifactDigest;
                if (suffix.endsWith(".png")) result = artifact;
                else if (artifact.size() != 0) {
                    throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Invalid capture status artifact.");
                }
            }
            if (result == null) return ResponseEntity.status(422).cacheControl(CacheControl.noStore()).build();
            if (result.size() > MAX_PNG_BYTES) {
                throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Invalid screenshot artifact.");
            }
            String key = result.key();
            var object = s3.getObjectAsBytes(get -> get.bucket(bucket).key(key));
            byte[] png = object.asByteArray();
            if (png.length < PNG_SIGNATURE.length || png.length > MAX_PNG_BYTES
                || !Arrays.equals(png, 0, PNG_SIGNATURE.length, PNG_SIGNATURE, 0, PNG_SIGNATURE.length)) {
                throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Invalid screenshot artifact.");
            }
            var imageResponse = ResponseEntity.ok().contentType(MediaType.IMAGE_PNG).cacheControl(CacheControl.noStore())
                .header("X-Content-Type-Options", "nosniff");
            String videoStatus = object.response().metadata().get("video-status");
            if ("ready".equals(videoStatus) || "timeout".equals(videoStatus) || "no-video".equals(videoStatus)) {
                imageResponse.header("X-Capture-Video-Status", videoStatus);
            }
            return imageResponse.body(png);
        } catch (SdkException exception) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Could not read the screenshot.", exception);
        }
    }

    private String validatedUrl(String value) {
        try {
            if (value == null || value.length() > 2048) throw new IllegalArgumentException();
            String url = value.strip();
            URI uri = URI.create(url);
            boolean https = "https".equalsIgnoreCase(uri.getScheme());
            boolean http = "http".equalsIgnoreCase(uri.getScheme());
            if ((!https && !http) || uri.getHost() == null || uri.getUserInfo() != null
                || (uri.getPort() != -1 && uri.getPort() != (https ? 443 : 80))) {
                throw new IllegalArgumentException();
            }
            String host = uri.getHost().toLowerCase(Locale.ROOT);
            if (publicWeb) {
                String dnsName = host.replaceFirst("\\.$", "");
                if (!dnsName.matches("[a-z0-9-]+(?:\\.[a-z0-9-]+)+")
                    || dnsName.matches(".*\\.(?:[0-9]+|0x[0-9a-f]*)$")
                    || dnsName.matches(".*\\.(localhost|local|internal|home\\.arpa)$")) {
                    throw new IllegalArgumentException();
                }
            } else if (!https || !allowedOrigins.contains("https://" + host)) {
                throw new IllegalArgumentException();
            }
            return uri.toASCIIString();
        } catch (IllegalArgumentException exception) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Enter a public website URL.");
        }
    }

    @PreDestroy
    void closeClients() {
        sqs.close();
        s3.close();
    }

    record CaptureRequest(String url) {}
    record CaptureAccepted(UUID jobId) {}
    private record ReviewQuestion(String question) {}
    private record CaptureJob(String jobId, String url, int width, int height, int deviceScaleFactor) {}
}
