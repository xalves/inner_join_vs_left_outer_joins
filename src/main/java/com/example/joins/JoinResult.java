package com.example.joins;

public class JoinResult {
    private int customerId;
    private String customerName;
    private String customerEmail;
    private Integer orderId; // Using Integer to allow null values
    private String product;
    private Double amount;
    
    public JoinResult(int customerId, String customerName, String customerEmail, 
                     Integer orderId, String product, Double amount) {
        this.customerId = customerId;
        this.customerName = customerName;
        this.customerEmail = customerEmail;
        this.orderId = orderId;
        this.product = product;
        this.amount = amount;
    }
    
    // Getters
    public int getCustomerId() {
        return customerId;
    }
    
    public String getCustomerName() {
        return customerName;
    }
    
    public String getCustomerEmail() {
        return customerEmail;
    }
    
    public Integer getOrderId() {
        return orderId;
    }
    
    public String getProduct() {
        return product;
    }
    
    public Double getAmount() {
        return amount;
    }
}
