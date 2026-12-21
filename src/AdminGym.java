import java.util.ArrayList;

public class AdminGym extends User{
    private ArrayList<CashPayment> cashPayment;

    public Member createMemberAccount(String name, String email){
        return new Member();
    }

    public void ManagePlan(MembershipPlan plan, double price, boolean active) {

    }

    public CashPayment recordCashPayment(Member member, MembershipPlan plan, double amount, String txid){
        return new CashPayment();
    }

    @Override
    public void showDashboard() {
        // TODO Auto-generated method stub
        
    }
}
