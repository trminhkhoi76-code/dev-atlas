# Architecture

DevAtlas is a modular monolith control plane, separate from the GCE execution plane. Build a stateless API and avoid launching Playwright or AI models locally. Static frontend and API can share an image initially. A later AI worker can use a separate container/task and external multimodal provider.

## Foundation
The module registry and health endpoint are available locally. The private EC2 pilot also enables capture submission and retrieves completed PNGs by job ID using its instance profile.

## Next boundaries
- Platform: identity, tenant ownership, module discovery.
- Jobs: durable state and idempotency, submission/reconciliation, bounded retries.
- Capture publishes the worker contract to SQS and serves a PNG from the matching private S3 prefix. The poll response represents artifact availability.
- Review: queue-driven evidence analysis; structured report; usage budgets and provider isolation.

Choose DynamoDB on-demand for durable job metadata after access patterns are defined. S3 remains private. EC2 and Fargate use IAM roles; never pass static AWS keys to UI. Use separate regional clients and distinct least-privilege policies. No direct calls to the capture VM from browser or backend.

## Release gates
Authentication/authorization and CSRF/rate limits before external deployment; origin validation and review of capture SSRF controls before enabling new targets; owner-scoped object access; secrets manager/task roles; CI, lockfile, dependency scan, image pinning, resource benchmarks and cost approval. Foundation is not a production-ready release.

AWS resources and UI design are separate PRs. Existing capture-service remains unchanged.
