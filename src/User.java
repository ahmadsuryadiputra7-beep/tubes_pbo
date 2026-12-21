public abstract class User {
    protected String id , name = "";
    private String email, passwordHash = "";

    public String getId() {
        return id;
    }
    public String getName() {
        return name;
    }
    public String getEmail() {
        return email;
    }

    public Boolean login(String email, String password) {
        return true;
    }

    public abstract void showDashboard();

}
