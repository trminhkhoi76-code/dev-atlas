# Capture job contract — current worker compatibility

Source: https://github.com/trminhkhoi76-code/capture-service/blob/feat/gce-screenshot-worker/src/job.js (inspected for foundation). The deployed worker may differ; confirm the deployed commit before integration.

SQS message body contains only jobId, url, width, height, deviceScaleFactor. No workflow metadata or extra properties. Standard queue; at-least-once delivery.

- jobId: 1–80 ASCII letters, digits, underscores or hyphens; generate unique IDs.
- url: HTTPS, maximum 2048 characters, no credentials, no non-default port, exact origin allowlisted by worker AND browser; do not assume arbitrary internet URLs work.
- width: integer 320–1920, default 1280.
- height: integer 240–1080, default 720.
- deviceScaleFactor: 1 or 2, default 1.
- physical pixel area <= 4,200,000.
- PNG viewport only.

Example:
```json
{"jobId":"atlas-example-01","url":"https://example.com/","width":1280,"height":720,"deviceScaleFactor":1}
```

Result key: captures/{jobId}-{hex SHA-256 of UTF-8 JSON.stringify([jobId, normalizedUrl, width, height, deviceScaleFactor])}.png. JS WHATWG URL normalization is significant. Do not assume Java URI normalization is equivalent. Integration must prove compatibility using shared golden fixtures or discover results by a unique job ID prefix with scoped ListBucket and validate exactly one object. Never expose arbitrary keys to clients.

Existing worker deletes messages after conditional S3 PUT succeeds or an existing object is reported. Object presence does not prove acknowledgement, processing state, or report quality. Absence does not distinguish queued, processing, retry, DLQ or expiration. SQS and S3 regions are independently configurable. Future event pipeline must account for same-region S3 notification destinations.

The EC2 pilot generates UUIDs, publishes the worker's five fields and uses the job ID prefix to locate and validate a single PNG in the private bucket.
