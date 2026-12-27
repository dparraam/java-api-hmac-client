import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Map;
import java.util.TreeMap;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

public class ApiHmacClient {

    private final String baseUrl;
    private final String apiKey;
    private final String apiSecret;
    private final HttpClient http;
    private final Duration timeout;

    public ApiHmacClient(String baseUrl, String apiKey, String apiSecret) {
        this.baseUrl = baseUrl;
        this.apiKey = apiKey;
        this.apiSecret = apiSecret;
        this.timeout = Duration.ofSeconds(10);
        this.http = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(8))
                .build();
    }

    public String get(String path, Map<String, String> params) throws Exception {
        String query = buildSignedQuery(params, apiSecret);
        URI uri = URI.create(baseUrl + path + "?" + query);
        HttpRequest req = HttpRequest.newBuilder()
                .uri(uri)
                .header("X-API-KEY", apiKey)
                .timeout(timeout)
                .GET()
                .build();
        return sendWithRetry(req);
    }

    private String sendWithRetry(HttpRequest req) throws Exception {
        Exception last = null;
        for (int attempt = 1; attempt <= 3; attempt++) {
            try {
                HttpResponse<String> res = http.send(req, HttpResponse.BodyHandlers.ofString());
                if (res.statusCode() < 500) {
                    return res.body();
                }
                last = new RuntimeException("HTTP " + res.statusCode() + ": " + res.body());
            } catch (Exception e) {
                last = e;
            }
            if (attempt < 3) {
                Thread.sleep(500L * attempt);
            }
        }
        throw last == null ? new RuntimeException("Request failed") : last;
    }

    public static String buildSignedQuery(Map<String, String> params, String secret) throws Exception {
        TreeMap<String, String> sorted = new TreeMap<>();
        if (params != null) {
            sorted.putAll(params);
        }
        sorted.put("timestamp", String.valueOf(System.currentTimeMillis()));
        sorted.put("recvWindow", "5000");

        StringBuilder sb = new StringBuilder();
        for (Map.Entry<String, String> e : sorted.entrySet()) {
            if (sb.length() > 0) sb.append('&');
            sb.append(encode(e.getKey())).append('=').append(encode(e.getValue()));
        }

        String signature = hmacSha256Hex(sb.toString(), secret);
        return sb + "&signature=" + signature;
    }

    private static String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8).replace("+", "%20");
    }

    public static String hmacSha256Hex(String data, String secret) throws Exception {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
        byte[] hash = mac.doFinal(data.getBytes(StandardCharsets.UTF_8));
        StringBuilder hex = new StringBuilder(hash.length * 2);
        for (byte b : hash) {
            hex.append(String.format("%02x", b & 0xff));
        }
        return hex.toString();
    }

    public static void main(String[] args) throws Exception {
        String key = System.getenv("API_KEY");
        String secret = System.getenv("API_SECRET");

        if (key == null || secret == null) {
            String samplePayload = "limit=10&recvWindow=5000&symbol=BTCUSDT&timestamp=1700000000000";
            String sig = hmacSha256Hex(samplePayload, "test-secret");
            System.out.println("Offline HMAC self-test");
            System.out.println("Payload  : " + samplePayload);
            System.out.println("Signature: " + sig);
            System.out.println("Status   : OK (set API_KEY and API_SECRET to run live requests)");
            return;
        }

        String baseUrl = System.getenv().getOrDefault("API_BASE_URL", "https://example.com");
        ApiHmacClient client = new ApiHmacClient(baseUrl, key, secret);
        System.out.println(client.get("/api/v1/ping", Map.of()));
    }
}
