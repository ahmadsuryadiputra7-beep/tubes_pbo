package gymflow.user;

import java.util.ArrayList;

import gymflow.membership.MembershipPlan;
import gymflow.payment.CashPayment;
import gymflow.payment.Invoice;

public class AdminGym extends User {
    private final ArrayList<CashPayment> cashPayments = new ArrayList<>();

    public AdminGym(String name, String email, String password) {
        super(name, email, password);
    }

    public AdminGym(String id, String name, String email, String passwordHash) {
        super(id, name, email, passwordHash);
    }

    public void managePlan(MembershipPlan plan, double price, boolean active) {
        plan.setPrice(price);
        plan.setActive(active);
    }

    public synchronized CashPayment recordCashPayment(Member member, Invoice invoice, double amount) {
        CashPayment payment = new CashPayment(amount, this);
        if (!member.payInvoice(invoice, payment)) {
            return null;
        }
        cashPayments.add(payment);
        return payment;
    }

    public synchronized void restoreCashPayment(CashPayment payment) {
        if (payment.getRecordedBy() != this) {
            throw new IllegalArgumentException("Pencatat pembayaran tunai tidak sesuai.");
        }
        cashPayments.add(payment);
    }

    @Override
    public synchronized void showDashboard() {
        System.out.printf("%nAdmin: %s | Pembayaran tunai tercatat: %d%n", getName(), cashPayments.size());
    }
}
