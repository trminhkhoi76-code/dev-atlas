# DevAtlas

A modular engineering workspace. The Website Capture module submits jobs to the Capture Service on GCE and retrieves PNG results from private S3.

## Foundation scope

Java 21, Spring Boot and React power the module registry, health endpoint and optional Website Capture. The EC2 pilot binds to localhost so operators can access it through AWS Systems Manager port forwarding.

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
npm ci
npm run dev
```

Open http://localhost:5173. The dev server proxies /api to localhost:8080. Backend API: http://localhost:8080/api/v1/modules and http://localhost:8080/actuator/health.

Alternatively run `docker compose up --build` and open http://localhost:8080. The container includes the built frontend served by Spring Boot; the host port binds to loopback only.

## Verification

```bash
(cd backend && mvn -B verify)
(cd frontend && npm ci && npm run build)
```

The frontend lockfile pins the dependency tree. Docker images use version-family tags. Pin image digests for release builds.

## EC2 capture deployment

Build the frontend and include its dist directory in the Spring Boot JAR under BOOT-INF/classes/static. Upload the JAR to the private artifact bucket as releases/devatlas/<sha256>.jar and run [the EC2 installer](deploy/install-ec2-jar.sh) through Systems Manager. The installer verifies the artifact digest, enables the systemd service and checks its health endpoint.

The instance profile grants SQS SendMessage and S3 access scoped to the captures and release prefixes. Enable public capture by using `public-web` as the installer's last argument once the Capture VM runs the restricted egress proxy with public mode enabled. For origin-restricted deployments, pass the same HTTPS origin list configured in the Capture Service. The UI accepts a website URL and previews the PNG with a download link once the capture is ready. See [UI packaging and release](docs/ui-integration.md) for the Nexoridge workspace.

## Boundaries

- `platform`: module catalog and platform endpoints.
- `jobs`: planned durable workflow/job lifecycle.
- `capture` sends jobs to SQS and reads artifacts from S3. Chromium runs on the Capture VM.
- `review`: opt-in screenshot review, evidence and follow-up API.
- `frontend`: presentation independent of backend integrations.
- `contracts`: cross-service message contract.
- `docs`: architecture and release gates.

See [architecture](docs/architecture.md), [capture contract](contracts/capture-job.md), [agent rules](docs/agent-review.md), and [UI brief](docs/ui-redesign.md).

Local mode leaves capture disabled. In AWS it uses the EC2 instance role.
