package gymflow.user;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import gymflow.membership.Membership;
import gymflow.membership.MembershipPlan;
import gymflow.payment.Invoice;
import gymflow.payment.Payment;

public class Member extends User {
    private final String memberId;
    private final LocalDate joinedAt;
    private Membership membership;
    private final ArrayList<Invoice> invoices;

    public Member(String name, String email, String password) {
        super(name, email, password);
        memberId = UUID.randomUUID().toString();
        joinedAt = LocalDate.now();
        invoices = new ArrayList<>();
    }

    public Member(String id, String name, String email, String passwordHash, String memberId,
            LocalDate joinedAt, Membership membership, List<Invoice> invoices) {
        super(id, name, email, passwordHash);
        this.memberId = memberId;
        this.joinedAt = joinedAt;
        this.membership = membership;
        this.invoices = new ArrayList<>(invoices);
    }

    public String getMemberId() {
        return memberId;
    }

    public LocalDate getJoinedAt() {
        return joinedAt;
    }

    public synchronized Invoice buyMembership(MembershipPlan plan) {
        if (plan == null || !plan.isAvailable()) {
            throw new IllegalArgumentException("Paket membership sedang tidak tersedia.");
        }
        Invoice invoice = new Invoice(plan);
        invoices.add(invoice);
        return invoice;
    }

    public synchronized boolean payInvoice(Invoice invoice, Payment payment) {
        if (!invoices.contains(invoice) || !Invoice.UNPAID.equals(invoice.getStatus())
                || payment == null || Double.compare(payment.getAmount(), invoice.getAmount()) != 0) {
            return false;
        }
        Membership updated = nextMembership(invoice.getPlan(), invoice.getDurationMonthsSnapshot());
        if (!invoice.pay(payment)) {
            return false;
        }
        membership = updated;
        return true;
    }

    public synchronized void applyMembership(MembershipPlan plan, int durationMonths) {
        membership = nextMembership(plan, durationMonths);
    }

    private Membership nextMembership(MembershipPlan plan, int durationMonths) {
        Membership updated = membership == null ? new Membership()
                : new Membership(membership.getId(), membership.getStartDate(), membership.getEndDate(),
                        membership.getStatus(), membership.getPlan());
        updated.activateOrExtend(plan, durationMonths);
        return updated;
    }

    public Membership getMembership() {
        return membership;
    }

    public synchronized ArrayList<Invoice> getInvoices() {
        return new ArrayList<>(invoices);
    }

    @Override
    public void showDashboard() {
        System.out.println("\nMember: " + getName());
        if (membership == null) {
            System.out.println("Belum memiliki membership.");
        } else {
            System.out.printf("Membership %s: %s (tanggal berakhir %s)%n",
                    membership.getStatus(), membership.getPlan().getName(), membership.getEndDate());
        }
        for (Invoice invoice : getInvoices()) {
            System.out.printf("%s | %s | Rp %.2f | %s%n", invoice.getInvoiceNumber(),
                    invoice.getPlanNameSnapshot(), invoice.getAmount(), invoice.getStatus());
        }
    }
}
