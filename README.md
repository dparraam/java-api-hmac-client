# java-api-hmac-client

Pure Java HTTP client (no external dependencies) for REST APIs that require HMAC-SHA256 request signing.

## Features
- `java.net.http.HttpClient` with connect/request timeouts
- Deterministic query sorting + `timestamp` + `recvWindow`
- HMAC-SHA256 hex signature using `javax.crypto`
- Automatic retries with backoff on transient errors (5xx / IOException)
- Credentials read from environment variables (never hardcoded)

## Requirements
- JDK 17+ (uses `java.net.http.HttpClient`)

## Compile & run self-test (offline)
```bash
javac ApiHmacClient.java
java ApiHmacClient
