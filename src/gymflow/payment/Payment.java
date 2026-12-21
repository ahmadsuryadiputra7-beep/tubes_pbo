package gymflow.payment;

import java.time.LocalDateTime;
import java.util.UUID;

public abstract class Payment {
    public static final String PAID = "PAID";

    protected final String id;
    protected final double amount;
    protected String status;
    protected LocalDateTime paidAt;
    private String invoiceId;

    protected Payment(double amount) {
        this(UUID.randomUUID().toString(), amount, "PENDING", null);
    }

    protected Payment(String id, double amount, String status, LocalDateTime paidAt) {
        if (!Double.isFinite(amount) || amount <= 0) {
            throw new IllegalArgumentException("Nominal pembayaran harus lebih dari nol.");
        }
        this.id = id;
        this.amount = amount;
        this.status = status;
        this.paidAt = paidAt;
    }

    public String getId() {
        return id;
    }

    public String getStatus() {
        return status;
    }
    public double getAmount() {
        return amount;
    }
    public LocalDateTime getPaidAt() {
        return paidAt;
    }

    protected void completePayment() {
        paidAt = LocalDateTime.now();
        status = PAID;
    }

    synchronized boolean processFor(String invoiceId) {
        if (this.invoiceId != null || !process() || !PAID.equals(status)) {
            return false;
        }
        attachTo(invoiceId);
        return true;
    }

    void attachTo(String invoiceId) {
        this.invoiceId = invoiceId;
    }

    public abstract boolean process();
}
