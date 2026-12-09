# Speed-Test Provider Feasibility, Licensing & Privacy Review

## 1. Evaluated Options

| Criterion | Option A: TRAI MySpeed SDK | Option B: LibreSpeed (Self-Hosted / Approved HTTPS) | Option C: Measurement Lab (M-Lab ndt7) |
| --- | --- | --- | --- |
| **Licensing** | Proprietary / controlled regulatory SDK | Official client is LGPL-3.0; protocol is simple HTTP/HTTPS (`empty.php` / `garbage.php`), allowing a clean MIT-licensed Java client | Apache-2.0 / Go & JS clients |
| **Access / Credentials** | Restricted; requires formal institutional approval & API keys from TRAI IT (`advisorit@trai.gov.in`) | Open; works with any self-hosted or explicitly authorized LibreSpeed HTTPS server | Open public servers |
| **Privacy & IP Retention** | Crowdsourced telemetry sent to TRAI Network Anubhav | Configurable; self-hosted servers can disable telemetry completely. Public community servers may log IP & ISP | Public open-data mandate: **publishes public IP address indefinitely** in BigQuery |
| **Infrastructure Permission** | Requires TRAI authorization; scraping private endpoints is prohibited | Self-hosted or explicitly authorized server only; public community servers lack SLA and third-party redistribution grant | Public use subject to M-Lab Acceptable Use Policy & public IP publication |
| **Payload Caps & Cancellation** | Controlled by external SDK | Full client control over download/upload byte caps (20 MB / 100 MB / 300 MB), timeouts, and immediate cancellation | Stream-based; less granular byte-cap control |
| **Suitability for 5G Guard** | **Blocked** without official TRAI developer credentials | **Selected architecture** (MIT-licensed HTTPS engine + user-configured/approved HTTPS server) | **Rejected as default** due to mandatory public IP publication |

## 2. Decision

5G Guard implements a **provider-abstracted, MIT-licensed LibreSpeed-compatible HTTPS speed-test engine** (`LibreSpeedHttpEngine` behind `SpeedTestProvider`):

- **No LGPL-3.0 code** is copied into the MIT codebase; the HTTP client uses standard `javax.net.ssl.HttpsURLConnection` bound to the active Android `Network`.
- **No unauthorized third-party public server** is hardcoded. Users can configure their own self-hosted or explicitly authorized LibreSpeed HTTPS server URL (validated for HTTPS, no private/loopback bypass unless explicitly testing local lab setups, no insecure TLS).
- **Honest metrics**: Measures HTTP request latency and jitter (not ICMP ping), download Mbps, upload Mbps, transferred payload bytes, and stops immediately on cancellation, timeout, data cap, or active network route change.
- **Explicit disclosure**: Before starting any test, the UI discloses the configured server host, estimated data usage, and that the server receives the device's public IP address and ordinary HTTPS request metadata.
