# Capture job contract — current worker compatibility

Source: https://github.com/trminhkhoi76-code/capture-service/blob/feat/gce-screenshot-worker/src/job.js (inspected for foundation). The deployed worker may differ; confirm the deployed commit before integration.

SQS message body contains only jobId, url, width, height, deviceScaleFactor. No workflow metadata or extra properties. Standard queue; at-least-once delivery.

- jobId: 1–80 ASCII letters, digits, underscores or hyphens; generate unique IDs.
- url: maximum 2048 characters, with the default HTTP(S) port and no credentials. Public mode resolves public IPv4 sites through the Capture proxy. The origin-restricted mode uses its configured HTTPS origin list.
- width: integer 320–1920, default 1280.
- height: integer 240–1080, default 720.
- deviceScaleFactor: 1 or 2, default 1.
- physical pixel area <= 4,200,000.
- PNG viewport only.

Example:
```json
{"jobId":"atlas-example-01","url":"https://example.com/","width":1280,"height":720,"deviceScaleFactor":1}
```

The result key is `captures/{jobId}-{digest}.png`, where the digest is the SHA-256 of UTF-8 `JSON.stringify([jobId, normalizedUrl, width, height, deviceScaleFactor])`. A rejected page produces an empty `.failed` marker under the same digest. The console looks up the unique job prefix and validates the artifact before returning it. A valid image takes precedence if a retried delivery also recorded a failure marker.

Existing worker deletes messages after conditional S3 PUT succeeds or an existing object is reported. Object presence does not prove acknowledgement, processing state, or report quality. Absence does not distinguish queued, processing, retry, DLQ or expiration. SQS and S3 regions are independently configurable. Future event pipeline must account for same-region S3 notification destinations.

The console image endpoint returns HTTP 200 with the PNG, 204 while the artifact is pending, or 422 when the renderer rejected the page.

PNG artifacts can carry the `video-status` metadata value `ready`, `timeout`, or `no-video`. The console passes it through to the UI as `X-Capture-Video-Status` and shows a warning for `timeout`.
