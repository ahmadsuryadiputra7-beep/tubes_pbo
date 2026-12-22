package gymflow.membership;

import java.time.LocalDate;
import java.util.Objects;
import java.util.UUID;

public class Membership {
    private final String id;
    private LocalDate startDate;
    private LocalDate endDate;
    private String status;
    private MembershipPlan plan;

    public Membership() {
        this(UUID.randomUUID().toString(), null, null, "INACTIVE", null);
    }

    public Membership(String id, LocalDate startDate, LocalDate endDate, String status, MembershipPlan plan) {
        this.id = id;
        this.startDate = startDate;
        this.endDate = endDate;
        this.status = status;
        this.plan = plan;
    }

    public void activateOrExtend(MembershipPlan plan, int durationMonths) {
        Objects.requireNonNull(plan, "Paket membership wajib ada.");
        if (durationMonths <= 0) {
            throw new IllegalArgumentException("Durasi membership harus lebih dari nol.");
        }
        LocalDate today = LocalDate.now();
        boolean extending = isActiveOn(today);
        LocalDate newEndDate = (extending ? endDate : today).plusMonths(durationMonths);
        if (newEndDate.getYear() > 9999) {
            throw new IllegalArgumentException("Tanggal akhir membership terlalu jauh.");
        }
        if (!extending) {
            startDate = today;
        }
        endDate = newEndDate;
        this.plan = plan;
        status = "ACTIVE";
    }

    public boolean isActive() {
        return isActiveOn(LocalDate.now());
    }

    private boolean isActiveOn(LocalDate day) {
        return "ACTIVE".equals(status) && !day.isBefore(startDate) && day.isBefore(endDate);
    }

    public String getId() {
        return id;
    }

    public LocalDate getStartDate() {
        return startDate;
    }

    public LocalDate getEndDate() {
        return endDate;
    }

    public MembershipPlan getPlan() {
        return plan;
    }

    public String getStatus() {
        if ("ACTIVE".equals(status) && !LocalDate.now().isBefore(endDate)) {
            return "EXPIRED";
        }
        return status;
    }
}
