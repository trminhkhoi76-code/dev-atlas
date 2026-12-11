# Nexoridge UI integration — existing EC2 console

UI source: dev-atlas-ui commit 655ab497398259ce8b5b1a01d813682c6ab253bd. Ported to the existing React/Vite frontend; no submodule, runtime remote download or new dependency. Dockerfile still builds the UI and packages dist into Spring Boot static resources. Existing endpoints remain unchanged. Browser uses relative /api/v1/modules, so same-origin HTTP now and HTTPS later work without frontend rebuild, CORS or ALB-specific hardcoded URL.

Temporary dev preview: http://devatlas-dev-alb-1136006478.ap-southeast-2.elb.amazonaws.com/ . This URL is operator supplied, not independently validated. No Terraform, listener, target group, security group, IAM, DNS or TLS changes in this PR. Do not expose sensitive data or credentials via HTTP; keep dev access restricted. Capture and review execution remain unimplemented, sample is clearly labeled, command sends no network request. No direct browser access to SQS/S3/worker.

## Release checklist

1. Merge reviewed PR after CI passes. Build linux/arm64 image for the existing Graviton EC2 (confirm architecture on host). Push to existing ECR repository using a new immutable git-SHA tag; use its digest for deployment.
2. On the existing EC2 through SSM, inspect running container name, image digest, port mapping, environment/mounts, resource limits and restart policy. Preserve those settings, including the actual ALB target host port (do not assume the old loopback-only example is correct). Back up the existing image digest and keep the old container/image for rollback. Do not change listeners or target groups.
3. Pull and smoke-test the new image on a separate loopback port if memory allows; otherwise schedule a short restart window. Check /, /assets/brand/mark.svg, /api/v1/modules and /actuator/health. Replace the current console container with the new digest using the same reviewed runtime settings, then verify target health and the HTTP URL. Roll back to old digest/settings if any probe fails.
4. Later add HTTPS on the ALB using ACM and redirect HTTP to HTTPS. No client origin config is required.

CI validates frontend type/build, Maven tests, container startup, health, existing API, served HTML, brand mark and Vite JS/CSS assets. CI does not deploy. The live console version and ALB target health must be verified by an authorized deployment operator. Browser screenshot/annotation interaction remains a manual acceptance test.
