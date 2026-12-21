import java.time.LocalDateTime;

public class Invoice {
    private String id, invoiceNumber, planNameSnapshot, status, idAdminGym;
    private double amount;
    private int durationSnapshot;
    private LocalDateTime dueAt;
    private MembershipPlan plan;
    private Payment payment;

    public boolean pay(Payment payment, MemberShip memberShip) {
        return true;
    }

    public void markAsPaid() {

    }

    public boolean isExpired() {
        return false;
    }

    public Payment getPayment() {
        return payment;
    }
}
