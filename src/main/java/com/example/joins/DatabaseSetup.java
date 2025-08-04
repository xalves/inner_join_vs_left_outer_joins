package com.example.joins;

import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;

public class DatabaseSetup {
    
    private final Connection connection;
    
    public DatabaseSetup(Connection connection) {
        this.connection = connection;
    }
    
    public void createTablesWithTestData() throws SQLException {
        Statement stmt = connection.createStatement();
        
        // Create customers table
        stmt.execute("CREATE TABLE customers (" +
            "id INTEGER PRIMARY KEY, " +
            "name TEXT NOT NULL, " +
            "email TEXT" +
            ")");
        
        // Create orders table
        stmt.execute("CREATE TABLE orders (" +
            "id INTEGER PRIMARY KEY, " +
            "customer_id INTEGER, " +
            "product TEXT NOT NULL, " +
            "amount DECIMAL(10,2)" +
            ")");
        
        // Insert test data into customers
        stmt.execute("INSERT INTO customers (id, name, email) VALUES (1, 'John Doe', 'john@example.com')");
        stmt.execute("INSERT INTO customers (id, name, email) VALUES (2, 'Jane Smith', 'jane@example.com')");
        stmt.execute("INSERT INTO customers (id, name, email) VALUES (3, 'Bob Wilson', 'bob@example.com')");
        
        // Insert test data into orders (note: customer_id 4 doesn't exist in customers)
        stmt.execute("INSERT INTO orders (id, customer_id, product, amount) VALUES (1, 1, 'Laptop', 999.99)");
        stmt.execute("INSERT INTO orders (id, customer_id, product, amount) VALUES (2, 2, 'Mouse', 29.99)");
        stmt.execute("INSERT INTO orders (id, customer_id, product, amount) VALUES (3, 4, 'Keyboard', 79.99)");
        
        stmt.close();
    }
}
