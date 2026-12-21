package gymflow;

import java.io.Console;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.NoSuchElementException;
import java.util.Scanner;
import java.util.function.Function;

import gymflow.membership.MembershipPlan;
import gymflow.payment.Invoice;
import gymflow.persistence.GymFlowStore;
import gymflow.user.AdminGym;
import gymflow.user.Member;
import gymflow.user.User;

public class GymFlowApp {
    private final ArrayList<User> users = new ArrayList<>();
    private final ArrayList<MembershipPlan> plans = new ArrayList<>();
    private User currentUser;

    private final GymFlowStore store;
    private final Console console = System.console();
    private final Scanner input = console == null ? new Scanner(System.in) : null;

    public GymFlowApp(GymFlowStore store) {
        this.store = store;
    }

    public void start() throws SQLException {
        refresh();
        try {
            while (true) {
                try {
                    if (currentUser == null) {
                        if (!guestMenu()) {
                            return;
                        }
                    } else if (currentUser instanceof Member member) {
                        memberMenu(member);
                    } else if (currentUser instanceof AdminGym admin) {
                        adminMenu(admin);
                    }
                    refresh();
                } catch (IllegalArgumentException e) {
                    System.out.println(e.getMessage());
                } catch (SQLException e) {
                    System.out.println(e.getErrorCode() == 1062
                            ? "Email atau nama paket sudah digunakan."
                            : "Operasi database gagal: " + e.getMessage());
                }
            }
        } catch (NoSuchElementException e) {
            // End of input exits the terminal app.
        }
    }

    public User login(String email, String password) throws SQLException {
        currentUser = null;
        refresh();
        String normalizedEmail = User.normalizeEmail(email);
        currentUser = users.stream().filter(user -> normalizedEmail.equalsIgnoreCase(user.getEmail()))
                .filter(user -> user.verifyPassword(password)).findFirst().orElse(null);
        return currentUser;
    }

    public Member registerMember(String name, String email, String password) throws SQLException {
        Member member = new Member(name, email, password);
        store.register(member);
        users.add(member);
        return member;
    }

    public void showActivePlans() {
        List<MembershipPlan> activePlans = activePlans();
        if (activePlans.isEmpty()) {
            System.out.println("Belum ada paket aktif.");
        }
        activePlans.forEach(plan -> System.out.println(describePlan(plan)));
    }

    private boolean guestMenu() throws SQLException {
        System.out.println("\nGymFlow\n1. Daftar member\n2. Login\n3. Lihat paket aktif\n0. Keluar");
        switch (read("Pilihan: ").strip()) {
            case "1" -> {
                registerMember(read("Nama: "), read("Email: "), readPassword());
                System.out.println("Pendaftaran berhasil. Silakan login.");
            }
            case "2" -> {
                if (login(read("Email: "), readPassword()) == null) {
                    System.out.println("Email atau password salah.");
                }
            }
            case "3" -> showActivePlans();
            case "0" -> {
                return false;
            }
            default -> System.out.println("Pilihan tidak valid.");
        }
        return true;
    }

    private void memberMenu(Member member) throws SQLException {
        member.showDashboard();
        System.out.println("1. Beli atau perpanjang membership\n2. Bayar QRIS (simulasi)\n0. Logout");
        switch (read("Pilihan: ").strip()) {
            case "1" -> {
                MembershipPlan plan = select(activePlans(), "paket aktif", GymFlowApp::describePlan);
                Invoice invoice = store.buyMembership(member.getMemberId(), plan.getId());
                System.out.println("Invoice dibuat: " + invoice.getInvoiceNumber());
            }
            case "2" -> {
                Invoice invoice = selectUnpaidInvoice(member);
                boolean paid = store.payByQris(member.getMemberId(), invoice.getId());
                System.out.println(paid ? "Pembayaran QRIS simulasi berhasil." : "Invoice tidak dapat dibayar.");
            }
            case "0" -> currentUser = null;
            default -> System.out.println("Pilihan tidak valid.");
        }
    }

    private void adminMenu(AdminGym admin) throws SQLException {
        admin.showDashboard();
        System.out.println("1. Tambah paket\n2. Ubah harga atau status paket\n3. Catat pembayaran tunai\n0. Logout");
        switch (read("Pilihan: ").strip()) {
            case "1" -> {
                MembershipPlan plan = new MembershipPlan(read("Nama paket: "), read("Tipe paket: "),
                        readAmount("Harga: "), Integer.parseInt(read("Durasi (bulan): ").strip()), true);
                store.addPlan(plan);
                System.out.println("Paket berhasil ditambahkan.");
            }
            case "2" -> {
                MembershipPlan plan = select(plans, "paket", GymFlowApp::describePlan);
                store.updatePlan(plan.getId(), admin.getId(), readAmount("Harga baru: "), readActive());
                System.out.println("Paket berhasil diubah.");
            }
            case "3" -> {
                List<Member> members = users.stream().filter(Member.class::isInstance)
                        .map(Member.class::cast).toList();
                Member member = select(members, "member", Member::getEmail);
                Invoice invoice = selectUnpaidInvoice(member);
                boolean paid = store.recordCashPayment(admin.getId(), member.getMemberId(), invoice.getId(),
                        readAmount("Nominal tunai: "));
                System.out.println(paid ? "Pembayaran tunai berhasil dicatat."
                        : "Pembayaran gagal: cek nominal dan status invoice.");
            }
            case "0" -> currentUser = null;
            default -> System.out.println("Pilihan tidak valid.");
        }
    }

    private void refresh() throws SQLException {
        GymFlowStore.Snapshot data = store.load();
        users.clear();
        users.addAll(data.users());
        plans.clear();
        plans.addAll(data.plans());
        if (currentUser != null) {
            String currentId = currentUser.getId();
            currentUser = users.stream().filter(user -> currentId.equals(user.getId())).findFirst().orElse(null);
        }
    }

    private List<MembershipPlan> activePlans() {
        return plans.stream().filter(MembershipPlan::isAvailable).toList();
    }

    private Invoice selectUnpaidInvoice(Member member) {
        List<Invoice> pending = member.getInvoices().stream()
                .filter(invoice -> Invoice.UNPAID.equals(invoice.getStatus())).toList();
        return select(pending, "invoice yang bisa dibayar", invoice -> String.format(
                "%s | %s | Rp %.2f", invoice.getInvoiceNumber(), invoice.getPlanNameSnapshot(), invoice.getAmount()));
    }

    private static String describePlan(MembershipPlan plan) {
        return String.format("%s (%s) | %d bulan | Rp %.2f | %s", plan.getName(), plan.getType(),
                plan.getDurationMonths(), plan.getPrice(), plan.isAvailable() ? "aktif" : "nonaktif");
    }

    private <T> T select(List<T> options, String label, Function<T, String> description) {
        if (options.isEmpty()) {
            throw new IllegalArgumentException("Belum ada " + label + ".");
        }
        for (int index = 0; index < options.size(); index++) {
            System.out.printf("%d. %s%n", index + 1, description.apply(options.get(index)));
        }
        int choice = Integer.parseInt(read("Pilih " + label + ": ").strip());
        if (choice < 1 || choice > options.size()) {
            throw new IllegalArgumentException("Pilihan tidak valid.");
        }
        return options.get(choice - 1);
    }

    private boolean readActive() {
        return switch (read("Aktif (y/t): ").strip().toLowerCase(Locale.ROOT)) {
            case "y" -> true;
            case "t" -> false;
            default -> throw new IllegalArgumentException("Masukkan y atau t.");
        };
    }

    private double readAmount(String prompt) {
        return Double.parseDouble(read(prompt).strip());
    }

    private String readPassword() {
        if (console == null) {
            return read("Password: ");
        }
        char[] value = console.readPassword("Password: ");
        if (value == null) {
            throw new NoSuchElementException();
        }
        try {
            return new String(value);
        } finally {
            Arrays.fill(value, '\0');
        }
    }

    private String read(String prompt) {
        if (console == null) {
            System.out.print(prompt);
            return input.nextLine();
        }
        String value = console.readLine("%s", prompt);
        if (value == null) {
            throw new NoSuchElementException();
        }
        return value;
    }
}
