package gymflow.config;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;

public class Config {
    private final String url;
    private final String user;
    private final String password;

    public Config() {
        this(System.getenv().getOrDefault("GYMFLOW_DB_URL", "jdbc:mysql://localhost:3306/tubes_pbo"),
                System.getenv().getOrDefault("GYMFLOW_DB_USER", "root"),
                System.getenv().getOrDefault("GYMFLOW_DB_PASSWORD", "password123"));
    }

    public Config(String url, String user, String password) {
        this.url = url;
        this.user = user;
        this.password = password;
    }

    public Connection openConnection() throws SQLException {
        return DriverManager.getConnection(url, user, password);
    }

    public void createTable() throws SQLException {
        try (Connection connection = openConnection(); Statement statement = connection.createStatement()) {
            statement.executeUpdate("""
                    CREATE TABLE IF NOT EXISTS users (
                        id VARCHAR(36) PRIMARY KEY,
                        email VARCHAR(100) NOT NULL UNIQUE,
                        name VARCHAR(100) NOT NULL,
                        password_hash VARCHAR(255) NOT NULL,
                        role ENUM('admin', 'user') NOT NULL
                    ) ENGINE=InnoDB
                    """);
            statement.executeUpdate("""
                    CREATE TABLE IF NOT EXISTS membership_plans (
                        id VARCHAR(36) PRIMARY KEY,
                        name VARCHAR(100) NOT NULL UNIQUE,
                        type VARCHAR(50) NOT NULL,
                        price DECIMAL(14, 2) NOT NULL,
                        duration_months INT NOT NULL,
                        is_active BOOLEAN NOT NULL
                    ) ENGINE=InnoDB
                    """);
            statement.executeUpdate("""
                    CREATE TABLE IF NOT EXISTS members (
                        id VARCHAR(36) PRIMARY KEY,
                        user_id VARCHAR(36) NOT NULL UNIQUE,
                        joined_at DATE NOT NULL,
                        FOREIGN KEY (user_id) REFERENCES users(id)
                    ) ENGINE=InnoDB
                    """);
            statement.executeUpdate("""
                    CREATE TABLE IF NOT EXISTS memberships (
                        id VARCHAR(36) PRIMARY KEY,
                        member_id VARCHAR(36) NOT NULL UNIQUE,
                        membership_plan_id VARCHAR(36) NOT NULL,
                        start_date DATE NOT NULL,
                        end_date DATE NOT NULL,
                        status VARCHAR(50) NOT NULL,
                        FOREIGN KEY (member_id) REFERENCES members(id),
                        FOREIGN KEY (membership_plan_id) REFERENCES membership_plans(id)
                    ) ENGINE=InnoDB
                    """);
            statement.executeUpdate("""
                    CREATE TABLE IF NOT EXISTS invoices (
                        id VARCHAR(36) PRIMARY KEY,
                        member_id VARCHAR(36) NOT NULL,
                        membership_plan_id VARCHAR(36) NOT NULL,
                        invoice_number VARCHAR(50) NOT NULL UNIQUE,
                        plan_name_snapshot VARCHAR(100) NOT NULL,
                        amount DECIMAL(14, 2) NOT NULL,
                        duration_months_snapshot INT NOT NULL,
                        status VARCHAR(50) NOT NULL,
                        issued_at TIMESTAMP(6) NOT NULL,
                        due_at TIMESTAMP(6) NOT NULL,
                        paid_at TIMESTAMP(6) NULL,
                        FOREIGN KEY (member_id) REFERENCES members(id),
                        FOREIGN KEY (membership_plan_id) REFERENCES membership_plans(id)
                    ) ENGINE=InnoDB
                    """);
            statement.executeUpdate("""
                    CREATE TABLE IF NOT EXISTS payments (
                        id VARCHAR(36) PRIMARY KEY,
                        invoice_id VARCHAR(36) NOT NULL UNIQUE,
                        recorded_by_user_id VARCHAR(36),
                        method VARCHAR(20) NOT NULL,
                        provider VARCHAR(50),
                        provider_reference VARCHAR(100),
                        amount DECIMAL(14, 2) NOT NULL,
                        status VARCHAR(50) NOT NULL,
                        paid_at TIMESTAMP(6) NULL,
                        FOREIGN KEY (invoice_id) REFERENCES invoices(id),
                        FOREIGN KEY (recorded_by_user_id) REFERENCES users(id)
                    ) ENGINE=InnoDB
                    """);
        }
    }
}
