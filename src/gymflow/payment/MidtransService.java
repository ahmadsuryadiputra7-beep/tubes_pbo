package gymflow.payment;

import java.io.IOException;
import java.math.BigDecimal;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class MidtransService {
    private final String serverKey = System.getenv("SERVER_KEY");
    private final boolean production = Boolean.parseBoolean(
        System.getenv().getOrDefault("MIDTRANS_IS_PRODUCTION", "false")
    );

    private final String snapUrl = production
        ? "https://app.midtrans.com/snap/v1/transactions"
        : "https://app.sandbox.midtrans.com/snap/v1/transactions";

    private final String apiUrl = production
        ? "https://api.midtrans.com/v2"
        : "https://api.sandbox.midtrans.com/v2";

    private final HttpClient client = HttpClient.newHttpClient();

    private String authorization() {
        if (serverKey == null || serverKey.isBlank()) {
            throw new IllegalStateException("SERVER_KEY belum dikonfigurasi.");
        }

        String credentials = serverKey + ":";
        String encoded = Base64.getEncoder().encodeToString(
            credentials.getBytes(StandardCharsets.UTF_8)
        );

        return "Basic " + encoded;
    }

    public String createPayment(String paymentId, double amount)
            throws IOException, InterruptedException {

        if (paymentId == null ||
            !paymentId.matches("[a-zA-Z0-9._~-]{1,50}")) {
            throw new IllegalArgumentException("Payment ID tidak valid.");
        }

        BigDecimal nominal = BigDecimal.valueOf(amount);

        if (nominal.compareTo(BigDecimal.ZERO) <= 0 ||
            nominal.stripTrailingZeros().scale() > 0) {
            throw new IllegalArgumentException(
                "Nominal harus berupa bilangan bulat positif."
            );
        }

        String body = """
            {
                "transaction_details": {
                    "order_id": "%s",
                    "gross_amount": %s
                },
                "credit_card": {
                    "secure": true
                }
            }
            """.formatted(paymentId, nominal.toPlainString());

        HttpRequest request = HttpRequest.newBuilder()
            .uri(URI.create(snapUrl))
            .header("Accept", "application/json")
            .header("Content-Type", "application/json")
            .header("Authorization", authorization())
            .POST(HttpRequest.BodyPublishers.ofString(body))
            .build();

        HttpResponse<String> response = client.send(
            request,
            HttpResponse.BodyHandlers.ofString()
        );

        if (response.statusCode() != 201) {
            throw new IOException(
                "Gagal membuat transaksi Midtrans (" +
                response.statusCode() + "): " + response.body()
            );
        }

        String redirectUrl = getJsonValue(
            response.body(), "redirect_url"
        );

        if (redirectUrl == null || redirectUrl.isBlank()) {
            throw new IOException(
                "Redirect URL tidak ditemukan: " + response.body()
            );
        }

        return redirectUrl;
    }

    public String checkStatus(String paymentId)
            throws IOException, InterruptedException {

        if (paymentId == null ||
            !paymentId.matches("[a-zA-Z0-9._~-]{1,50}")) {
            throw new IllegalArgumentException("Payment ID tidak valid.");
        }

        String encodedId = URLEncoder.encode(
            paymentId, StandardCharsets.UTF_8
        );

        HttpRequest request = HttpRequest.newBuilder()
            .uri(URI.create(apiUrl + "/" + encodedId + "/status"))
            .header("Accept", "application/json")
            .header("Authorization", authorization())
            .GET()
            .build();

        HttpResponse<String> response = client.send(
            request,
            HttpResponse.BodyHandlers.ofString()
        );

        if (response.statusCode() != 200) {
            throw new IOException(
                "Gagal mengecek status (" +
                response.statusCode() + "): " + response.body()
            );
        }

        String status = getJsonValue(
            response.body(), "transaction_status"
        );

        if (status == null) {
            throw new IOException(
                "Status transaksi tidak ditemukan: " + response.body()
            );
        }

        return status;
    }

    private String getJsonValue(String json, String key) {
        Pattern pattern = Pattern.compile(
            "\"" + Pattern.quote(key) +
            "\"\\s*:\\s*\"([^\"]*)\""
        );

        Matcher matcher = pattern.matcher(json);

        return matcher.find() ? matcher.group(1) : null;
    }
}