import java.net.ConnectException;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

public class Config {
    private String url = "jdbc:mysql://localhost:3306/tubes_pbo";
    private String user = "root";
    private String password = "password123";
    private Connection conn;


    public Config() {
        try{
            conn = DriverManager.getConnection(url,user,password);
            System.out.println("ok");
        }catch(SQLException e){
            System.out.println(e.getMessage());
        }
    }

    public void createTable() {
        String sql =  """
         CREATE TABLE IF NOT EXISTS users (
             id VARCHAR(36) PRIMARY KEY,
             email VARCHAR(100) UNIQUE NOT NULL,
             name VARCHAR(100) NOT NULL,
             password_hash VARCHAR(255) NOT NULL,
             role ENUM('admin', 'user') NOT NULL,
             email_verified BOOLEAN DEFAULT FALSE,
             status VARCHAR(50) NOT NULL
         );""";

        if (conn != null) {
            try {
                Statement stmt = conn.createStatement();
                stmt.executeUpdate(sql);
                System.out.println("Table Aman");
            } catch (SQLException e) {
                System.out.println(e.getMessage());
            }
        }
    }
}
