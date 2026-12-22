package gymflow;

import java.sql.SQLException;

import gymflow.config.Config;
import gymflow.persistence.GymFlowStore;

public class App {
    public static void main(String[] args) {
        Config config = new Config();
        GymFlowStore store = new GymFlowStore(config);
        String adminEmail = System.getenv("GYMFLOW_ADMIN_EMAIL");
        String adminPassword = System.getenv("GYMFLOW_ADMIN_PASSWORD");
        try {
            if ((adminEmail == null) != (adminPassword == null)) {
                throw new IllegalArgumentException("Isi GYMFLOW_ADMIN_EMAIL dan GYMFLOW_ADMIN_PASSWORD bersamaan.");
            }
            config.createTable();
            if (adminEmail != null) {
                store.ensureAdmin(adminEmail, adminPassword);
            }
            new GymFlowApp(store).start();
        } catch (SQLException e) {
            System.err.println("GymFlow tidak bisa mengakses MySQL: " + e.getMessage());
            System.exit(1);
        } catch (IllegalArgumentException e) {
            System.err.println(e.getMessage());
            System.exit(1);
        }
    }
}
