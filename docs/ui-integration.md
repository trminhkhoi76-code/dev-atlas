# Nexoridge UI integration

DevAtlas serves the React console at `/` and the Nexoridge Capture workspace at `/nexoridge/index.html`. The React console keeps its module registry and provides the live Capture form and workspace link when Capture is available. Both interfaces use the same-origin DevAtlas API.

## Release to the existing EC2 console

1. Build the React frontend and stage its `dist/` files at `static/` in the backend's build resources.
2. Stage the merged [dev-atlas-ui](https://github.com/trminhkhoi76-code/dev-atlas-ui) files at `static/nexoridge/`. Include its HTML, capture and review JavaScript, styles and brand assets. The standalone workspace release must include both repositories' source revisions.
3. Package the Spring Boot JAR and use the [EC2 installer](../deploy/install-ec2-jar.sh) through Systems Manager. The installer checks the SHA-256 digest of the private S3 release artifact and restarts the existing systemd service.
4. Check health, the module registry, the root console and the Nexoridge workspace through the ALB. Submit a public URL and confirm the resulting PNG. Keep the prior JAR for rollback.

AI Review requires a configured vision provider. See the [review configuration](agent-review.md). The existing HTTP development listener is for operator use from approved IPs.

Repository CI checks the frontend build, Maven tests and container startup. The EC2 release also checks the packaged standalone workspace and the deployed ALB.
