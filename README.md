# DevAtlas

A modular engineering workspace, independent of the existing Capture Service (GCE / Playwright).

## Foundation scope

Java 21 + Spring Boot 4.2, React + TypeScript + Vite, the Nexoridge workspace UI, a read-only module registry, health endpoints, contract documentation, local Docker Compose and CI. Live read-only module registry, illustrative screenshot demo, no AWS/AI calls, no authentication or persistent job store yet. The temporary HTTP dev preview must not accept credentials or sensitive inputs; keep access restricted.

## Quick start

Prerequisites: Java 21, Maven 3.9+, Node.js 22.12+ (22 LTS), npm.

Terminal 1:
```bash
cd backend
mvn spring-boot:run
```

Terminal 2:
```bash
cd frontend
npm install
npm run dev
```

Open http://localhost:5173. The dev server proxies /api to localhost:8080. Backend API: http://localhost:8080/api/v1/modules and http://localhost:8080/actuator/health.

Alternatively run `docker compose up --build` and open http://localhost:8080. The container includes the built frontend served by Spring Boot; the host port binds to loopback only.

## Verification

```bash
(cd backend && mvn -B verify)
(cd frontend && npm install && npm run build)
```

The first npm installation generates a lockfile; review and commit it before using npm ci in a release pipeline. Docker images use version-family tags; pin digests for release builds.

## Boundaries

- `platform`: module catalog and platform endpoints.
- `jobs`: planned durable workflow/job lifecycle.
- `capture`: planned SQS/S3 adapter; never run Chromium here.
- `review`: planned evidence-only AI review worker and report schema.
- `frontend`: presentation independent of backend integrations.
- `contracts`: cross-service message contract.
- `docs`: architecture and release gates.

See [architecture](docs/architecture.md), [capture contract](contracts/capture-job.md), [agent rules](docs/agent-review.md), and [UI brief](docs/ui-redesign.md).

No cloud provisioning or credential configuration is necessary for this foundation. The existing EC2 console and ALB can serve UI and API from the same container; see [deployment notes](docs/ui-integration.md). Do not copy credentials into Git or browser bundles.
