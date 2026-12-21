package gymflow.payment;

import java.time.LocalDateTime;

public class QrisPayment extends Payment {
    private final String provider;
    private final MidtransService midtrans = new MidtransService();
    private String providerReference;

    public QrisPayment(double amount) {
        super(amount);
        provider = "MIDTRANS_SIMULATION";
    }

    public QrisPayment(String id, double amount, String status, LocalDateTime paidAt,
            String provider, String providerReference) {
        super(id, amount, status, paidAt);
        this.provider = provider;
        this.providerReference = providerReference;
    }

    @Override
    public synchronized boolean process() {
        if (PAID.equals(status)) {
            return true;
        }
        if (providerReference == null) {
            providerReference = midtrans.createQris(id, amount);
        }
        if (!PAID.equals(verifyStatus())) {
            return false;
        }
        completePayment();
        return true;
    }

    public synchronized String verifyStatus() {
        if (PAID.equals(status)) {
            return status;
        }
        return midtrans.checkStatus(providerReference);
    }

    public String getProvider() {
        return provider;
    }

    public String getProviderReference() {
        return providerReference;
    }
}
