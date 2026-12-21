public class MembershipPlan {
    private String id, name, type;
    private double price;
    private int durationMonths;
    private boolean isActive;


    public String getName() {
        return name;
    }
    
    public double getPrice() {
        return price;
    }

    public int getDurationMonths() {
        return durationMonths;
    }

    public boolean isAvailable() {
        return true;
    }

    public void setPrice(double price) {
        this.price = price;
    }

    public void setActive(boolean isActive) {
        this.isActive = isActive;
    }
}
