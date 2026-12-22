package gymflow.membership;

import java.math.BigDecimal;
import java.util.UUID;

public class MembershipPlan {
    private final String id;
    private final String name;
    private final String type;
    private double price;
    private final int durationMonths;
    private boolean isActive;

    public MembershipPlan(String name, String type, double price, int durationMonths, boolean active) {
        this(UUID.randomUUID().toString(), name, type, price, durationMonths, active);
    }

    public MembershipPlan(String id, String name, String type, double price, int durationMonths, boolean active) {
        this.id = id;
        this.name = requiredText(name, 100, "Nama paket");
        this.type = requiredText(type, 50, "Tipe paket");
        if (durationMonths <= 0) {
            throw new IllegalArgumentException("Durasi paket harus lebih dari nol.");
        }
        this.durationMonths = durationMonths;
        this.price = validatedPrice(price);
        this.isActive = active;
    }

    public String getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getType() {
        return type;
    }

    public double getPrice() {
        return price;
    }

    public int getDurationMonths() {
        return durationMonths;
    }

    public boolean isAvailable() {
        return isActive;
    }

    public void setPrice(double price) {
        this.price = validatedPrice(price);
    }

    public void setActive(boolean isActive) {
        this.isActive = isActive;
    }

    private static double validatedPrice(double price) {
        if (!Double.isFinite(price) || price <= 0 || price >= 1_000_000_000_000d
                || BigDecimal.valueOf(price).stripTrailingZeros().scale() > 2) {
            throw new IllegalArgumentException("Harga harus positif, di bawah satu triliun, dan maksimal dua desimal.");
        }
        return price;
    }

    private static String requiredText(String value, int maxLength, String label) {
        if (value == null || value.isBlank() || value.strip().length() > maxLength) {
            throw new IllegalArgumentException(label + " harus berisi 1–" + maxLength + " karakter.");
        }
        return value.strip();
    }
}
