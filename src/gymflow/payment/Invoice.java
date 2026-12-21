package gymflow.payment;

import java.time.LocalDateTime;
import java.util.Objects;
import java.util.UUID;

import gymflow.membership.MembershipPlan;

public class Invoice {
    public static final String UNPAID = "UNPAID";
    public static final String PAID = "PAID";
    public static final String EXPIRED = "EXPIRED";

    private final String id;
    private final String invoiceNumber;
    private final String planNameSnapshot;
    private final double amount;
    private final int durationMonthsSnapshot;
    private String status;
    private final LocalDateTime issuedAt;
    private final LocalDateTime dueAt;
    private LocalDateTime paidAt;
    private final MembershipPlan plan;
    private Payment payment;

    public Invoice(MembershipPlan plan) {
        this(UUID.randomUUID().toString(), plan, LocalDateTime.now());
    }

    private Invoice(String id, MembershipPlan plan, LocalDateTime issuedAt) {
        this(id, "INV-" + id, plan.getName(), plan.getPrice(), plan.getDurationMonths(),
                UNPAID, issuedAt, issuedAt.plusHours(24), null, plan, null);
    }

    public Invoice(String id, String invoiceNumber, String planNameSnapshot, double amount,
            int durationMonthsSnapshot, String status, LocalDateTime issuedAt, LocalDateTime dueAt,
            LocalDateTime paidAt, MembershipPlan plan, Payment payment) {
        this.id = id;
        this.invoiceNumber = invoiceNumber;
        this.planNameSnapshot = planNameSnapshot;
        this.amount = amount;
        this.durationMonthsSnapshot = durationMonthsSnapshot;
        this.status = status;
        this.issuedAt = issuedAt;
        this.dueAt = dueAt;
        this.paidAt = paidAt;
        this.plan = Objects.requireNonNull(plan);
        this.payment = payment;
        if (payment != null) {
            payment.attachTo(id);
        }
    }

    public synchronized boolean pay(Payment payment) {
        if (!UNPAID.equals(getStatus()) || this.payment != null || payment == null
                || Double.compare(amount, payment.getAmount()) != 0 || !payment.processFor(id)) {
            return false;
        }
        this.payment = payment;
        markAsPaid();
        return true;
    }

    public synchronized void markAsPaid() {
        if (payment == null || !Payment.PAID.equals(payment.getStatus())) {
            throw new IllegalStateException("Invoice belum memiliki pembayaran yang berhasil.");
        }
        status = PAID;
        paidAt = payment.getPaidAt();
    }

    public boolean isExpired() {
        return EXPIRED.equals(status) || (UNPAID.equals(status) && !LocalDateTime.now().isBefore(dueAt));
    }

    public String getId() {
        return id;
    }

    public String getInvoiceNumber() {
        return invoiceNumber;
    }

    public String getPlanNameSnapshot() {
        return planNameSnapshot;
    }

    public double getAmount() {
        return amount;
    }

    public LocalDateTime getIssuedAt() {
        return issuedAt;
    }

    public LocalDateTime getDueAt() {
        return dueAt;
    }

    public LocalDateTime getPaidAt() {
        return paidAt;
    }

    public MembershipPlan getPlan() {
        return plan;
    }

    public int getDurationMonthsSnapshot() {
        return durationMonthsSnapshot;
    }

    public Payment getPayment() {
        return payment;
    }

    public String getStatus() {
        return isExpired() ? EXPIRED : status;
    }
}
