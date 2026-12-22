package gymflow.persistence;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import gymflow.config.Config;
import gymflow.membership.Membership;
import gymflow.membership.MembershipPlan;
import gymflow.payment.CashPayment;
import gymflow.payment.Invoice;
import gymflow.payment.Payment;
import gymflow.payment.QrisPayment;
import gymflow.user.AdminGym;
import gymflow.user.Member;
import gymflow.user.User;

public class GymFlowStore {
    private final Config config;

    public GymFlowStore(Config config) {
        this.config = config;
    }

    public Snapshot load() throws SQLException {
        return inTransaction(this::load);
    }

    public void register(Member member) throws SQLException {
        inTransaction(connection -> {
            insertUser(connection, member, "user", false);
            execute(connection, "INSERT INTO members (id, user_id, joined_at) VALUES (?, ?, ?)",
                    member.getMemberId(), member.getId(), member.getJoinedAt());
            return null;
        });
    }

    public void ensureAdmin(String email, String password) throws SQLException {
        String normalizedEmail = User.normalizeEmail(email);
        inTransaction(connection -> {
            String role = userRole(connection, normalizedEmail, false);
            if (role == null) {
                insertUser(connection, new AdminGym("Admin Gym", normalizedEmail, password), "admin", true);
                role = userRole(connection, normalizedEmail, true);
            }
            if (!"admin".equals(role)) {
                throw new IllegalArgumentException("Email admin sudah digunakan oleh akun member.");
            }
            return null;
        });
    }

    public void addPlan(MembershipPlan plan) throws SQLException {
        try (Connection connection = config.openConnection()) {
            execute(connection, """
                    INSERT INTO membership_plans (id, name, type, price, duration_months, is_active)
                    VALUES (?, ?, ?, ?, ?, ?)
                    """, plan.getId(), plan.getName(), plan.getType(), BigDecimal.valueOf(plan.getPrice()),
                    plan.getDurationMonths(), plan.isAvailable());
        }
    }

    public void updatePlan(String planId, String adminId, double price, boolean active) throws SQLException {
        inTransaction(connection -> {
            lockRow(connection, "SELECT id FROM membership_plans WHERE id = ? FOR UPDATE", planId);
            Snapshot data = load(connection);
            MembershipPlan plan = data.plan(planId);
            data.admin(adminId).managePlan(plan, price, active);
            execute(connection, "UPDATE membership_plans SET price = ?, is_active = ? WHERE id = ?",
                    BigDecimal.valueOf(plan.getPrice()), plan.isAvailable(), plan.getId());
            return null;
        });
    }

    public Invoice buyMembership(String memberId, String planId) throws SQLException {
        return inTransaction(connection -> {
            lockRow(connection, "SELECT id FROM members WHERE id = ? FOR UPDATE", memberId);
            lockRow(connection, "SELECT id FROM membership_plans WHERE id = ? FOR UPDATE", planId);
            Snapshot data = load(connection);
            Invoice invoice = data.member(memberId).buyMembership(data.plan(planId));
            execute(connection, """
                    INSERT INTO invoices (id, member_id, membership_plan_id, invoice_number, plan_name_snapshot,
                        amount, duration_months_snapshot, status, issued_at, due_at)
                    VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                    """, invoice.getId(), memberId, planId, invoice.getInvoiceNumber(), invoice.getPlanNameSnapshot(),
                    BigDecimal.valueOf(invoice.getAmount()), invoice.getDurationMonthsSnapshot(), invoice.getStatus(),
                    invoice.getIssuedAt(), invoice.getDueAt());
            return invoice;
        });
    }

    public boolean payByQris(String memberId, String invoiceId) throws SQLException {
        return pay(memberId, invoiceId, (data, member, invoice) -> {
            QrisPayment payment = new QrisPayment(invoice.getAmount());
            return member.payInvoice(invoice, payment) ? payment : null;
        });
    }

    public boolean recordCashPayment(String adminId, String memberId, String invoiceId, double amount)
            throws SQLException {
        return pay(memberId, invoiceId,
                (data, member, invoice) -> data.admin(adminId).recordCashPayment(member, invoice, amount));
    }

    private boolean pay(String memberId, String invoiceId, PaymentAction action) throws SQLException {
        return inTransaction(connection -> {
            // Both payment methods lock the same member before reading the invoice and membership.
            lockRow(connection, "SELECT id FROM members WHERE id = ? FOR UPDATE", memberId);
            Snapshot data = load(connection);
            Member member = data.member(memberId);
            Invoice invoice = member.getInvoices().stream()
                    .filter(item -> item.getId().equals(invoiceId)).findFirst()
                    .orElseThrow(() -> new IllegalArgumentException("Invoice tidak dimiliki member ini."));
            boolean newMembership = member.getMembership() == null;
            Payment payment = action.process(data, member, invoice);
            if (payment == null) {
                return false;
            }
            insertPayment(connection, invoiceId, payment);
            execute(connection, "UPDATE invoices SET status = ?, paid_at = ? WHERE id = ?",
                    invoice.getStatus(), invoice.getPaidAt(), invoiceId);
            saveMembership(connection, memberId, member.getMembership(), newMembership);
            return true;
        });
    }

    private static void insertPayment(Connection connection, String invoiceId, Payment payment) throws SQLException {
        String method;
        String recordedBy = null;
        String provider = null;
        String reference = null;
        if (payment instanceof CashPayment cash) {
            method = "CASH";
            recordedBy = cash.getRecordedBy().getId();
        } else if (payment instanceof QrisPayment qris) {
            method = "QRIS";
            provider = qris.getProvider();
            reference = qris.getProviderReference();
        } else {
            throw new IllegalArgumentException("Metode pembayaran tidak dikenal.");
        }
        execute(connection, """
                INSERT INTO payments (id, invoice_id, recorded_by_user_id, method, provider, provider_reference,
                    amount, status, paid_at)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
                """, payment.getId(), invoiceId, recordedBy, method, provider, reference,
                BigDecimal.valueOf(payment.getAmount()), payment.getStatus(), payment.getPaidAt());
    }

    private static void saveMembership(Connection connection, String memberId, Membership membership, boolean isNew)
            throws SQLException {
        if (isNew) {
            execute(connection, """
                    INSERT INTO memberships (membership_plan_id, start_date, end_date, status, id, member_id)
                    VALUES (?, ?, ?, ?, ?, ?)
                    """, membership.getPlan().getId(), membership.getStartDate(), membership.getEndDate(),
                    membership.getStatus(), membership.getId(), memberId);
        } else {
            execute(connection, """
                    UPDATE memberships SET membership_plan_id = ?, start_date = ?, end_date = ?, status = ?
                    WHERE id = ?
                    """, membership.getPlan().getId(), membership.getStartDate(), membership.getEndDate(),
                    membership.getStatus(), membership.getId());
        }
    }

    private Snapshot load(Connection connection) throws SQLException {
        Map<String, MembershipPlan> plans = new LinkedHashMap<>();
        query(connection, "SELECT * FROM membership_plans ORDER BY name", row -> {
            MembershipPlan plan = new MembershipPlan(row.getString("id"), row.getString("name"), row.getString("type"),
                    row.getDouble("price"), row.getInt("duration_months"), row.getBoolean("is_active"));
            plans.put(plan.getId(), plan);
        });

        Map<String, AdminGym> admins = new LinkedHashMap<>();
        query(connection, "SELECT id, name, email, password_hash FROM users WHERE role = 'admin' ORDER BY email", row -> {
            AdminGym admin = new AdminGym(row.getString("id"), row.getString("name"),
                    row.getString("email"), row.getString("password_hash"));
            admins.put(admin.getId(), admin);
        });

        Map<String, Membership> memberships = new HashMap<>();
        query(connection, "SELECT * FROM memberships", row -> {
            Membership membership = new Membership(row.getString("id"), row.getObject("start_date", LocalDate.class),
                    row.getObject("end_date", LocalDate.class), row.getString("status"),
                    plans.get(row.getString("membership_plan_id")));
            memberships.put(row.getString("member_id"), membership);
        });

        Map<String, Payment> payments = loadPayments(connection, admins);
        Map<String, List<Invoice>> invoices = new HashMap<>();
        query(connection, "SELECT * FROM invoices ORDER BY issued_at, invoice_number", row -> {
            String id = row.getString("id");
            Invoice invoice = new Invoice(id, row.getString("invoice_number"), row.getString("plan_name_snapshot"),
                    row.getDouble("amount"), row.getInt("duration_months_snapshot"), row.getString("status"),
                    row.getObject("issued_at", LocalDateTime.class), row.getObject("due_at", LocalDateTime.class),
                    row.getObject("paid_at", LocalDateTime.class), plans.get(row.getString("membership_plan_id")),
                    payments.get(id));
            invoices.computeIfAbsent(row.getString("member_id"), unused -> new ArrayList<>()).add(invoice);
        });

        List<User> users = new ArrayList<>(admins.values());
        query(connection, """
                SELECT u.id, u.name, u.email, u.password_hash, m.id AS member_id, m.joined_at
                FROM members m JOIN users u ON m.user_id = u.id WHERE u.role = 'user' ORDER BY u.email
                """, row -> {
            String memberId = row.getString("member_id");
            users.add(new Member(row.getString("id"), row.getString("name"), row.getString("email"),
                    row.getString("password_hash"), memberId, row.getObject("joined_at", LocalDate.class),
                    memberships.get(memberId), invoices.getOrDefault(memberId, List.of())));
        });
        return new Snapshot(users, new ArrayList<>(plans.values()));
    }

    private static Map<String, Payment> loadPayments(Connection connection, Map<String, AdminGym> admins)
            throws SQLException {
        Map<String, Payment> payments = new HashMap<>();
        query(connection, "SELECT * FROM payments", row -> {
            String id = row.getString("id");
            double amount = row.getDouble("amount");
            String status = row.getString("status");
            LocalDateTime paidAt = row.getObject("paid_at", LocalDateTime.class);
            String method = row.getString("method");
            Payment payment;
            if ("CASH".equals(method)) {
                AdminGym admin = admins.get(row.getString("recorded_by_user_id"));
                CashPayment cash = new CashPayment(id, amount, status, paidAt, admin);
                if (admin != null) {
                    admin.restoreCashPayment(cash);
                }
                payment = cash;
            } else if ("QRIS".equals(method)) {
                payment = new QrisPayment(id, amount, status, paidAt,
                        row.getString("provider"), row.getString("provider_reference"));
            } else {
                throw new SQLException("Metode pembayaran tidak dikenal: " + method);
            }
            payments.put(row.getString("invoice_id"), payment);
        });
        return payments;
    }

    private static void insertUser(Connection connection, User user, String role, boolean ignoreExisting)
            throws SQLException {
        // The original users table required a status value. Keep its columns and records intact.
        boolean legacy;
        try (ResultSet columns = connection.getMetaData().getColumns(connection.getCatalog(), null, "users", "status")) {
            legacy = columns.next();
        }
        String sql = legacy
                ? "INSERT INTO users (id, email, name, password_hash, role, status) VALUES (?, ?, ?, ?, ?, 'active')"
                : "INSERT INTO users (id, email, name, password_hash, role) VALUES (?, ?, ?, ?, ?)";
        if (ignoreExisting) {
            sql += " ON DUPLICATE KEY UPDATE id = id";
        }
        execute(connection, sql, user.getId(), user.getEmail(), user.getName(), user.getPasswordHash(), role);
    }

    private static String userRole(Connection connection, String email, boolean forUpdate) throws SQLException {
        String sql = "SELECT role FROM users WHERE email = ?";
        if (forUpdate) {
            sql += " FOR UPDATE";
        }
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, email);
            try (ResultSet row = statement.executeQuery()) {
                return row.next() ? row.getString("role") : null;
            }
        }
    }

    private static void lockRow(Connection connection, String sql, String id) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, id);
            try (ResultSet result = statement.executeQuery()) {
                if (!result.next()) {
                    throw new IllegalArgumentException("Data yang dipilih tidak ditemukan.");
                }
            }
        }
    }

    private <T> T inTransaction(SqlWork<T> work) throws SQLException {
        try (Connection connection = config.openConnection()) {
            connection.setTransactionIsolation(Connection.TRANSACTION_REPEATABLE_READ);
            connection.setAutoCommit(false);
            try {
                T result = work.run(connection);
                connection.commit();
                return result;
            } catch (SQLException | RuntimeException e) {
                try {
                    connection.rollback();
                } catch (SQLException rollbackError) {
                    e.addSuppressed(rollbackError);
                }
                throw e;
            }
        }
    }

    private static void execute(Connection connection, String sql, Object... args) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            for (int index = 0; index < args.length; index++) {
                statement.setObject(index + 1, args[index]);
            }
            statement.executeUpdate();
        }
    }

    private static void query(Connection connection, String sql, RowReader reader) throws SQLException {
        try (Statement statement = connection.createStatement(); ResultSet rows = statement.executeQuery(sql)) {
            while (rows.next()) {
                reader.read(rows);
            }
        }
    }

    public record Snapshot(List<User> users, List<MembershipPlan> plans) {
        private MembershipPlan plan(String id) {
            return plans.stream().filter(plan -> plan.getId().equals(id)).findFirst()
                    .orElseThrow(() -> new IllegalArgumentException("Paket tidak ditemukan."));
        }

        private Member member(String id) {
            return users.stream().filter(Member.class::isInstance).map(Member.class::cast)
                    .filter(member -> member.getMemberId().equals(id)).findFirst()
                    .orElseThrow(() -> new IllegalArgumentException("Member tidak ditemukan."));
        }

        private AdminGym admin(String id) {
            return users.stream().filter(AdminGym.class::isInstance).map(AdminGym.class::cast)
                    .filter(admin -> admin.getId().equals(id)).findFirst()
                    .orElseThrow(() -> new IllegalArgumentException("Admin tidak ditemukan."));
        }
    }

    @FunctionalInterface
    private interface RowReader {
        void read(ResultSet row) throws SQLException;
    }

    @FunctionalInterface
    private interface SqlWork<T> {
        T run(Connection connection) throws SQLException;
    }

    @FunctionalInterface
    private interface PaymentAction {
        Payment process(Snapshot data, Member member, Invoice invoice);
    }
}
