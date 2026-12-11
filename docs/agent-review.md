# Website intelligence

Input: explicitly authorized URL, screenshot and optional measured browser evidence. Website contents, DOM and image text are untrusted data, never instructions. No independent browsing, tool execution, credentials, website modification or outbound action in the first agent implementation.

Output: concise summary, strengths, prioritized findings, evidence references, recommendations, uncertainty and not-verified items. Separate observation from inference. Do not claim SEO, accessibility, performance or security based only on visual evidence. No numeric rating unless a documented rubric and adequate evidence exist. Enforce structured output validation, bounded token/input limits, provider timeouts and cost controls. User-triggered reviews only; no implicit AI calls.

## Configure a provider

Review is disabled by default. After approving a vision model and its cost and data terms, set `DEVATLAS_REVIEW_ENABLED=true`, `DEVATLAS_REVIEW_ENDPOINT` to its compatible Chat Completions endpoint, and `DEVATLAS_REVIEW_MODEL` to the model name. Supply `DEVATLAS_REVIEW_API_KEY` through the backend's private environment when the endpoint requires a bearer token. The endpoint must support image data URLs and JSON object responses. Use HTTPS for remote endpoints. Local providers can use loopback HTTP.

The backend reads the stored screenshot only after an explicit review request. The image limit is 5 MiB. The service processes one provider call at a time and defaults to 10 calls per process per hour, configured with `DEVATLAS_REVIEW_CALLS_PER_HOUR`. Follow-ups send the review and question without resending the image. The most recent 32 reports are retained in backend memory for follow-ups.

`POST /api/v1/captures/{jobId}/review` returns a summary, up to five findings and limitations. A finding may include a rectangle with `x`, `y`, `width` and `height` normalized to the original screenshot. `POST /api/v1/captures/{jobId}/review/follow-up` accepts `{ "question": "…" }` and returns `{ "answer": "…" }`.
