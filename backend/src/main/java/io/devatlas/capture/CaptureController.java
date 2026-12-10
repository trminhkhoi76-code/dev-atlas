package io.devatlas.capture;

import java.net.URI;
import java.time.Duration;
import java.util.Arrays;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import jakarta.annotation.PreDestroy;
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
    private final Set<String> allowedOrigins;

    CaptureController(JsonMapper json,
                      @Value("${CAPTURE_QUEUE_URL}") String queueUrl,
                      @Value("${CAPTURE_BUCKET}") String bucket,
                      @Value("${CAPTURE_QUEUE_REGION}") String queueRegion,
                      @Value("${CAPTURE_S3_REGION}") String s3Region,
                      @Value("${CAPTURE_ALLOWED_ORIGINS}") String origins) {
        this.json = json;
        this.queueUrl = queueUrl;
        this.bucket = bucket;
        this.allowedOrigins = Arrays.stream(origins.split(","))
            .map(String::strip).filter(origin -> !origin.isEmpty()).collect(Collectors.toUnmodifiableSet());
        if (allowedOrigins.isEmpty()) {
            throw new IllegalArgumentException("CAPTURE_ALLOWED_ORIGINS must contain at least one HTTPS origin.");
        }
        this.sqs = SqsClient.builder().region(Region.of(queueRegion))
            .overrideConfiguration(config -> config.apiCallTimeout(Duration.ofSeconds(8))).build();
        this.s3 = S3Client.builder().region(Region.of(s3Region))
            .overrideConfiguration(config -> config.apiCallTimeout(Duration.ofSeconds(12))).build();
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
            var found = s3.listObjectsV2(list -> list.bucket(bucket).prefix(prefix).maxKeys(2));
            if (found.contents().isEmpty()) return ResponseEntity.noContent().build();
            if (Boolean.TRUE.equals(found.isTruncated()) || found.contents().size() != 1) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Multiple artifacts match this capture.");
            }
            var result = found.contents().getFirst();
            if (result.size() > MAX_PNG_BYTES || !result.key().substring(prefix.length()).matches("[0-9a-f]{64}\\.png")) {
                throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Invalid screenshot artifact.");
            }
            byte[] png = s3.getObjectAsBytes(get -> get.bucket(bucket).key(result.key())).asByteArray();
            if (png.length < PNG_SIGNATURE.length || png.length > MAX_PNG_BYTES
                || !Arrays.equals(png, 0, PNG_SIGNATURE.length, PNG_SIGNATURE, 0, PNG_SIGNATURE.length)) {
                throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Invalid screenshot artifact.");
            }
            return ResponseEntity.ok().contentType(MediaType.IMAGE_PNG).cacheControl(CacheControl.noStore())
                .header("X-Content-Type-Options", "nosniff")
                .body(png);
        } catch (SdkException exception) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Could not read the screenshot.", exception);
        }
    }

    private String validatedUrl(String value) {
        try {
            if (value == null || value.length() > 2048) throw new IllegalArgumentException();
            String url = value.strip();
            URI uri = URI.create(url);
            if (!"https".equalsIgnoreCase(uri.getScheme()) || uri.getHost() == null || uri.getUserInfo() != null
                || (uri.getPort() != -1 && uri.getPort() != 443)
                || !allowedOrigins.contains("https://" + uri.getHost().toLowerCase(Locale.ROOT))) {
                throw new IllegalArgumentException();
            }
            return url;
        } catch (IllegalArgumentException exception) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Use an HTTPS URL on an approved origin.");
        }
    }

    @PreDestroy
    void closeClients() {
        sqs.close();
        s3.close();
    }

    record CaptureRequest(String url) {}
    record CaptureAccepted(UUID jobId) {}
    private record CaptureJob(String jobId, String url, int width, int height, int deviceScaleFactor) {}
}
