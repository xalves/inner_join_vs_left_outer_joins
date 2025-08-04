package com.example.joins;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

public class JoinOperations {
    
    private final Connection connection;
    
    public JoinOperations(Connection connection) {
        this.connection = connection;
    }
    
    public List<JoinResult> performInnerJoin() throws SQLException {
        List<JoinResult> results = new ArrayList<>();
        
        String sql = "SELECT c.id, c.name, c.email, o.id as order_id, o.product, o.amount " +
                    "FROM customers c " +
                    "INNER JOIN orders o ON c.id = o.customer_id " +
                    "ORDER BY c.id";
        
        Statement stmt = connection.createStatement();
        ResultSet rs = stmt.executeQuery(sql);
        
        while (rs.next()) {
            JoinResult result = new JoinResult(
                rs.getInt("id"),
                rs.getString("name"),
                rs.getString("email"),
                rs.getInt("order_id"),
                rs.getString("product"),
                rs.getDouble("amount")
            );
            results.add(result);
        }
        
        rs.close();
        stmt.close();
        
        return results;
    }
    
    public List<JoinResult> performLeftOuterJoin() throws SQLException {
        List<JoinResult> results = new ArrayList<>();
        
        String sql = "SELECT c.id, c.name, c.email, o.id as order_id, o.product, o.amount " +
                    "FROM customers c " +
                    "LEFT OUTER JOIN orders o ON c.id = o.customer_id " +
                    "ORDER BY c.id";
        
        Statement stmt = connection.createStatement();
        ResultSet rs = stmt.executeQuery(sql);
        
        while (rs.next()) {
            // Handle potential nulls from the right side of the join
            Integer orderId = rs.getObject("order_id") != null ? rs.getInt("order_id") : null;
            String product = rs.getString("product");
            Double amount = rs.getObject("amount") != null ? rs.getDouble("amount") : null;
            
            JoinResult result = new JoinResult(
                rs.getInt("id"),
                rs.getString("name"),
                rs.getString("email"),
                orderId,
                product,
                amount
            );
            results.add(result);
        }
        
        rs.close();
        stmt.close();
        
        return results;
    }
}
