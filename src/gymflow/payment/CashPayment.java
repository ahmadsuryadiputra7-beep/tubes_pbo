package gymflow.payment;

import java.time.LocalDateTime;
import java.util.Objects;

import gymflow.user.AdminGym;

public class CashPayment extends Payment {
    private final AdminGym recordedBy;

    public CashPayment(double amount, AdminGym recordedBy) {
        super(amount);
        this.recordedBy = Objects.requireNonNull(recordedBy, "Pembayaran tunai harus dicatat admin.");
    }

    public CashPayment(String id, double amount, String status, LocalDateTime paidAt, AdminGym recordedBy) {
        super(id, amount, status, paidAt);
        this.recordedBy = recordedBy;
    }

    @Override
    public synchronized boolean process() {
        if (!PAID.equals(status)) {
            completePayment();
        }
        return true;
    }

    public AdminGym getRecordedBy() {
        return recordedBy;
    }
}
