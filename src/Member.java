import java.time.LocalDate;
import java.util.ArrayList;

public class Member extends User{
    private LocalDate joinedAt;
    private MemberShip membership;
    private ArrayList<Invoice> invoices;

   @Override
   public void showDashboard() {
       // TODO Auto-generated method stub
       
   }

   public Invoice buyMembership(MembershipPlan data) {
    return new Invoice();
   }

   public MemberShip getMembership() {
    return membership;
   }

   public ArrayList<Invoice> getInvoices() {
    return invoices;
   }

   
}
