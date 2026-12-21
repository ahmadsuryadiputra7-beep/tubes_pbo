import java.time.LocalDateTime;

public abstract class Payment {
    protected String id, status;
    protected  double amount;
    protected LocalDateTime paidAt;

    public String getStatus() {
        return status;
    }
    public double getAmount() {
        return amount;
    }
    public LocalDateTime getPaidAt() {
        return paidAt;
    }

    public abstract boolean process();
    public abstract String verifyStatus();
}
