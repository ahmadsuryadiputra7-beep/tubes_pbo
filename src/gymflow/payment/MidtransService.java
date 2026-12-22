package gymflow.payment;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

public class MidtransService {
    private final Set<String> simulatedPayments = ConcurrentHashMap.newKeySet();

    public String createQris(String paymentId, double amount) {
        if (paymentId == null || paymentId.isBlank() || !Double.isFinite(amount) || amount <= 0) {
            throw new IllegalArgumentException("Data pembayaran QRIS tidak valid.");
        }
        String reference = "SIM-" + paymentId;
        simulatedPayments.add(reference);
        return reference;
    }

    public String checkStatus(String providerReference) {
        return providerReference != null && simulatedPayments.contains(providerReference)
                ? Payment.PAID : "NOT_FOUND";
    }
}
