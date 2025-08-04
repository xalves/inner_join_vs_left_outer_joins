package com.example.joins;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.AfterEach;
import static org.junit.jupiter.api.Assertions.*;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.ResultSet;
import java.util.List;
import java.util.stream.Collectors;
import java.util.Arrays;

public class JoinComparisonTest {
    
    private Connection connection;
    private DatabaseSetup databaseSetup;
    
    @BeforeEach
    void setUp() throws SQLException {
        connection = DriverManager.getConnection("jdbc:sqlite::memory:");
        databaseSetup = new DatabaseSetup(connection);
    }
    
    @AfterEach
    void tearDown() throws SQLException {
        if (connection != null) {
            connection.close();
        }
    }
    
    @Test
    void shouldCreateSampleTablesWithTestData() throws SQLException {
        // When
        databaseSetup.createTablesWithTestData();
        
        // Then - verify customers table exists and has data
        Statement stmt = connection.createStatement();
        ResultSet customersResult = stmt.executeQuery("SELECT COUNT(*) FROM customers");
        assertTrue(customersResult.next());
        int customerCount = customersResult.getInt(1);
        assertTrue(customerCount > 0, "Customers table should contain test data");
        
        // Then - verify orders table exists and has data
        ResultSet ordersResult = stmt.executeQuery("SELECT COUNT(*) FROM orders");
        assertTrue(ordersResult.next());
        int orderCount = ordersResult.getInt(1);
        assertTrue(orderCount > 0, "Orders table should contain test data");
        
        stmt.close();
    }
    
    @Test
    void shouldVerifyTableStructureAndDataIntegrity() throws SQLException {
        // Given
        databaseSetup.createTablesWithTestData();
        
        // When & Then - verify customers table structure
        Statement stmt = connection.createStatement();
        ResultSet customersStructure = stmt.executeQuery("SELECT id, name, email FROM customers WHERE id = 1");
        assertTrue(customersStructure.next(), "Should have at least one customer record");
        assertEquals(1, customersStructure.getInt("id"));
        assertEquals("John Doe", customersStructure.getString("name"));
        assertEquals("john@example.com", customersStructure.getString("email"));
        
        // Then - verify orders table structure
        ResultSet ordersStructure = stmt.executeQuery("SELECT id, customer_id, product, amount FROM orders WHERE id = 1");
        assertTrue(ordersStructure.next(), "Should have at least one order record");
        assertEquals(1, ordersStructure.getInt("id"));
        assertEquals(1, ordersStructure.getInt("customer_id"));
        assertEquals("Laptop", ordersStructure.getString("product"));
        assertEquals(999.99, ordersStructure.getDouble("amount"), 0.01);
        
        // Then - verify data integrity (customer with no orders exists)
        ResultSet customerWithoutOrders = stmt.executeQuery("SELECT COUNT(*) FROM customers WHERE id = 3");
        assertTrue(customerWithoutOrders.next());
        assertEquals(1, customerWithoutOrders.getInt(1), "Customer 3 (Bob Wilson) should exist");
        
        // Then - verify orphaned order exists (order with non-existent customer)
        ResultSet orphanedOrder = stmt.executeQuery("SELECT COUNT(*) FROM orders WHERE customer_id = 4");
        assertTrue(orphanedOrder.next());
        assertEquals(1, orphanedOrder.getInt(1), "Order with customer_id 4 should exist (orphaned record)");
        
        stmt.close();
    }
    
    @Test
    void shouldPerformInnerJoinOnMatchingRecords() throws SQLException {
        // Given
        databaseSetup.createTablesWithTestData();
        JoinOperations joinOps = new JoinOperations(connection);
        
        // When
        List<JoinResult> results = joinOps.performInnerJoin();
        
        // Then - should only return records where customers have matching orders
        assertEquals(2, results.size(), "Inner join should return only 2 matching records");
        
        // Verify first result (John Doe with Laptop)
        JoinResult firstResult = results.get(0);
        assertEquals(1, firstResult.getCustomerId());
        assertEquals("John Doe", firstResult.getCustomerName());
        assertEquals("john@example.com", firstResult.getCustomerEmail());
        assertEquals(1, firstResult.getOrderId());
        assertEquals("Laptop", firstResult.getProduct());
        assertEquals(999.99, firstResult.getAmount(), 0.01);
        
        // Verify second result (Jane Smith with Mouse)
        JoinResult secondResult = results.get(1);
        assertEquals(2, secondResult.getCustomerId());
        assertEquals("Jane Smith", secondResult.getCustomerName());
        assertEquals("jane@example.com", secondResult.getCustomerEmail());
        assertEquals(2, secondResult.getOrderId());
        assertEquals("Mouse", secondResult.getProduct());
        assertEquals(29.99, secondResult.getAmount(), 0.01);
    }
    
    @Test
    void shouldExcludeNonMatchingRecordsFromLeftTable() throws SQLException {
        // Given
        databaseSetup.createTablesWithTestData();
        JoinOperations joinOps = new JoinOperations(connection);
        
        // When
        List<JoinResult> results = joinOps.performInnerJoin();
        
        // Then - Bob Wilson (customer id 3) should not appear in results because he has no orders
        boolean bobWilsonFound = results.stream()
            .anyMatch(result -> result.getCustomerId() == 3);
        assertFalse(bobWilsonFound, "Bob Wilson (customer id 3) should be excluded from inner join results as he has no orders");
        
        // Verify that only customers with orders are included
        assertEquals(2, results.size(), "Only customers with matching orders should be included");
        
        // Verify the customer IDs that are included
        List<Integer> customerIds = results.stream()
            .map(JoinResult::getCustomerId)
            .distinct()
            .sorted()
            .collect(Collectors.toList());
        assertEquals(Arrays.asList(1, 2), customerIds, "Only customer IDs 1 and 2 should be present");
        
        // Double-check by verifying Bob Wilson exists in customers table but not in join results
        Statement stmt = connection.createStatement();
        ResultSet bobExists = stmt.executeQuery("SELECT COUNT(*) FROM customers WHERE id = 3 AND name = 'Bob Wilson'");
        assertTrue(bobExists.next());
        assertEquals(1, bobExists.getInt(1), "Bob Wilson should exist in customers table");
        stmt.close();
    }
    
    @Test
    void shouldExcludeNonMatchingRecordsFromRightTable() throws SQLException {
        // Given
        databaseSetup.createTablesWithTestData();
        JoinOperations joinOps = new JoinOperations(connection);
        
        // When
        List<JoinResult> results = joinOps.performInnerJoin();
        
        // Then - Order with customer_id 4 should not appear in results because customer doesn't exist
        boolean orphanedOrderFound = results.stream()
            .anyMatch(result -> result.getOrderId() != null && result.getOrderId() == 3);
        assertFalse(orphanedOrderFound, "Order with id 3 (customer_id 4) should be excluded from inner join results as customer doesn't exist");
        
        // Verify that only orders with existing customers are included
        assertEquals(2, results.size(), "Only orders with matching customers should be included");
        
        // Verify the order IDs that are included (orders 1 and 2 only)
        List<Integer> orderIds = results.stream()
            .map(JoinResult::getOrderId)
            .sorted()
            .collect(Collectors.toList());
        assertEquals(Arrays.asList(1, 2), orderIds, "Only order IDs 1 and 2 should be present");
        
        // Double-check by verifying the orphaned order exists in orders table but not in join results
        Statement stmt = connection.createStatement();
        ResultSet orphanedOrderExists = stmt.executeQuery("SELECT COUNT(*) FROM orders WHERE id = 3 AND customer_id = 4");
        assertTrue(orphanedOrderExists.next());
        assertEquals(1, orphanedOrderExists.getInt(1), "Orphaned order (id=3, customer_id=4) should exist in orders table");
        stmt.close();
    }
    
    @Test
    void shouldReturnCorrectColumnStructureForInnerJoin() throws SQLException {
        // Given
        databaseSetup.createTablesWithTestData();
        JoinOperations joinOps = new JoinOperations(connection);
        
        // When
        List<JoinResult> results = joinOps.performInnerJoin();
        
        // Then - verify we have results to test column structure
        assertFalse(results.isEmpty(), "Should have inner join results to test column structure");
        
        JoinResult firstResult = results.get(0);
        
        // Then - verify all expected customer columns are present and populated
        assertNotNull(firstResult.getCustomerId(), "Customer ID should not be null");
        assertNotNull(firstResult.getCustomerName(), "Customer name should not be null");
        assertNotNull(firstResult.getCustomerEmail(), "Customer email should not be null");
        
        // Then - verify all expected order columns are present and populated
        assertNotNull(firstResult.getOrderId(), "Order ID should not be null");
        assertNotNull(firstResult.getProduct(), "Product should not be null");
        assertNotNull(firstResult.getAmount(), "Amount should not be null");
        
        // Then - verify data types and reasonable values
        assertTrue(firstResult.getCustomerId() > 0, "Customer ID should be positive");
        assertTrue(firstResult.getOrderId() > 0, "Order ID should be positive");
        assertTrue(firstResult.getAmount() > 0, "Amount should be positive");
        assertFalse(firstResult.getCustomerName().trim().isEmpty(), "Customer name should not be empty");
        assertFalse(firstResult.getProduct().trim().isEmpty(), "Product should not be empty");
        assertTrue(firstResult.getCustomerEmail().contains("@"), "Customer email should contain @ symbol");
        
        // Then - verify all results have the same column structure (no nulls for inner join)
        for (JoinResult result : results) {
            assertNotNull(result.getCustomerId(), "All results should have customer ID");
            assertNotNull(result.getCustomerName(), "All results should have customer name");
            assertNotNull(result.getCustomerEmail(), "All results should have customer email");
            assertNotNull(result.getOrderId(), "All results should have order ID");
            assertNotNull(result.getProduct(), "All results should have product");
            assertNotNull(result.getAmount(), "All results should have amount");
        }
    }
    
    @Test
    void shouldPerformLeftOuterJoinIncludingAllLeftTableRecords() throws SQLException {
        // Given
        databaseSetup.createTablesWithTestData();
        JoinOperations joinOps = new JoinOperations(connection);
        
        // When
        List<JoinResult> results = joinOps.performLeftOuterJoin();
        
        // Then - should return all customers (including those without orders)
        assertEquals(3, results.size(), "Left outer join should return all 3 customers");
        
        // Verify all customer IDs are present (1, 2, 3)
        List<Integer> customerIds = results.stream()
            .map(JoinResult::getCustomerId)
            .sorted()
            .collect(Collectors.toList());
        assertEquals(Arrays.asList(1, 2, 3), customerIds, "All customer IDs should be present in left outer join");
        
        // Verify Bob Wilson (customer 3) is included even though he has no orders
        boolean bobWilsonFound = results.stream()
            .anyMatch(result -> result.getCustomerId() == 3 && "Bob Wilson".equals(result.getCustomerName()));
        assertTrue(bobWilsonFound, "Bob Wilson (customer 3) should be included in left outer join even without orders");
        
        // Verify customers with orders have their order data populated
        JoinResult johnDoeResult = results.stream()
            .filter(result -> result.getCustomerId() == 1)
            .findFirst()
            .orElseThrow(() -> new AssertionError("John Doe should be in results"));
        assertEquals("John Doe", johnDoeResult.getCustomerName());
        assertEquals(1, johnDoeResult.getOrderId().intValue());
        assertEquals("Laptop", johnDoeResult.getProduct());
        
        JoinResult janeSmithResult = results.stream()
            .filter(result -> result.getCustomerId() == 2)
            .findFirst()
            .orElseThrow(() -> new AssertionError("Jane Smith should be in results"));
        assertEquals("Jane Smith", janeSmithResult.getCustomerName());
        assertEquals(2, janeSmithResult.getOrderId().intValue());
        assertEquals("Mouse", janeSmithResult.getProduct());
    }
    
    @Test
    void shouldIncludeMatchingRecordsFromRightTable() throws SQLException {
        // Given
        databaseSetup.createTablesWithTestData();
        JoinOperations joinOps = new JoinOperations(connection);
        
        // When
        List<JoinResult> results = joinOps.performLeftOuterJoin();
        
        // Then - verify that customers with orders have complete order information
        List<JoinResult> customersWithOrders = results.stream()
            .filter(result -> result.getOrderId() != null)
            .collect(Collectors.toList());
        assertEquals(2, customersWithOrders.size(), "Should have 2 customers with orders");
        
        // Verify John Doe's order details are included
        JoinResult johnDoeWithOrder = customersWithOrders.stream()
            .filter(result -> result.getCustomerId() == 1)
            .findFirst()
            .orElseThrow(() -> new AssertionError("John Doe with order should be in results"));
        assertEquals("John Doe", johnDoeWithOrder.getCustomerName());
        assertEquals("john@example.com", johnDoeWithOrder.getCustomerEmail());
        assertEquals(1, johnDoeWithOrder.getOrderId().intValue());
        assertEquals("Laptop", johnDoeWithOrder.getProduct());
        assertEquals(999.99, johnDoeWithOrder.getAmount(), 0.01);
        
        // Verify Jane Smith's order details are included
        JoinResult janeSmithWithOrder = customersWithOrders.stream()
            .filter(result -> result.getCustomerId() == 2)
            .findFirst()
            .orElseThrow(() -> new AssertionError("Jane Smith with order should be in results"));
        assertEquals("Jane Smith", janeSmithWithOrder.getCustomerName());
        assertEquals("jane@example.com", janeSmithWithOrder.getCustomerEmail());
        assertEquals(2, janeSmithWithOrder.getOrderId().intValue());
        assertEquals("Mouse", janeSmithWithOrder.getProduct());
        assertEquals(29.99, janeSmithWithOrder.getAmount(), 0.01);
        
        // Verify that orphaned order (customer_id 4) is NOT included in left outer join
        // because there's no matching customer in the left table
        boolean orphanedOrderFound = results.stream()
            .anyMatch(result -> result.getOrderId() != null && result.getOrderId() == 3);
        assertFalse(orphanedOrderFound, "Orphaned order (id=3, customer_id=4) should not appear in left outer join as customer doesn't exist");
    }
    
    @Test
    void shouldShowNullValuesForNonMatchingRightTableColumns() throws SQLException {
        // Given
        databaseSetup.createTablesWithTestData();
        JoinOperations joinOps = new JoinOperations(connection);
        
        // When
        List<JoinResult> results = joinOps.performLeftOuterJoin();
        
        // Then - find Bob Wilson who has no orders
        JoinResult bobWilsonResult = results.stream()
            .filter(result -> result.getCustomerId() == 3)
            .findFirst()
            .orElseThrow(() -> new AssertionError("Bob Wilson should be in left outer join results"));
        
        // Verify customer information is populated
        assertEquals(3, bobWilsonResult.getCustomerId());
        assertEquals("Bob Wilson", bobWilsonResult.getCustomerName());
        assertEquals("bob@example.com", bobWilsonResult.getCustomerEmail());
        
        // Verify order columns are NULL for non-matching records
        assertNull(bobWilsonResult.getOrderId(), "Order ID should be null for customer without orders");
        assertNull(bobWilsonResult.getProduct(), "Product should be null for customer without orders");
        assertNull(bobWilsonResult.getAmount(), "Amount should be null for customer without orders");
        
        // Then - verify customers with orders don't have null order values
        List<JoinResult> customersWithOrders = results.stream()
            .filter(result -> result.getOrderId() != null)
            .collect(Collectors.toList());
        
        for (JoinResult result : customersWithOrders) {
            assertNotNull(result.getOrderId(), "Customers with orders should have non-null order ID");
            assertNotNull(result.getProduct(), "Customers with orders should have non-null product");
            assertNotNull(result.getAmount(), "Customers with orders should have non-null amount");
        }
        
        // Then - verify the contrast: we have both null and non-null order values in the same result set
        long recordsWithNullOrders = results.stream()
            .filter(result -> result.getOrderId() == null)
            .count();
        long recordsWithNonNullOrders = results.stream()
            .filter(result -> result.getOrderId() != null)
            .count();
        
        assertEquals(1, recordsWithNullOrders, "Should have exactly 1 record with null order values (Bob Wilson)");
        assertEquals(2, recordsWithNonNullOrders, "Should have exactly 2 records with non-null order values");
    }
    
    @Test
    void shouldReturnCorrectColumnStructureForLeftOuterJoin() throws SQLException {
        // Given
        databaseSetup.createTablesWithTestData();
        JoinOperations joinOps = new JoinOperations(connection);
        
        // When
        List<JoinResult> results = joinOps.performLeftOuterJoin();
        
        // Then - verify we have results to test column structure
        assertFalse(results.isEmpty(), "Should have left outer join results to test column structure");
        assertEquals(3, results.size(), "Left outer join should return 3 records");
        
        // Then - verify ALL records have customer columns populated (never null in left outer join)
        for (JoinResult result : results) {
            assertNotNull(result.getCustomerId(), "Customer ID should never be null in left outer join");
            assertNotNull(result.getCustomerName(), "Customer name should never be null in left outer join");
            assertNotNull(result.getCustomerEmail(), "Customer email should never be null in left outer join");
            assertTrue(result.getCustomerId() > 0, "Customer ID should be positive");
            assertFalse(result.getCustomerName().trim().isEmpty(), "Customer name should not be empty");
            assertTrue(result.getCustomerEmail().contains("@"), "Customer email should contain @ symbol");
        }
        
        // Then - verify records WITH orders have complete order column structure
        List<JoinResult> recordsWithOrders = results.stream()
            .filter(result -> result.getOrderId() != null)
            .collect(Collectors.toList());
        assertEquals(2, recordsWithOrders.size(), "Should have 2 records with orders");
        
        for (JoinResult result : recordsWithOrders) {
            assertNotNull(result.getOrderId(), "Order ID should not be null for matching records");
            assertNotNull(result.getProduct(), "Product should not be null for matching records");
            assertNotNull(result.getAmount(), "Amount should not be null for matching records");
            assertTrue(result.getOrderId() > 0, "Order ID should be positive");
            assertFalse(result.getProduct().trim().isEmpty(), "Product should not be empty");
            assertTrue(result.getAmount() > 0, "Amount should be positive");
        }
        
        // Then - verify records WITHOUT orders have null order columns
        List<JoinResult> recordsWithoutOrders = results.stream()
            .filter(result -> result.getOrderId() == null)
            .collect(Collectors.toList());
        assertEquals(1, recordsWithoutOrders.size(), "Should have 1 record without orders");
        
        JoinResult recordWithoutOrder = recordsWithoutOrders.get(0);
        assertNull(recordWithoutOrder.getOrderId(), "Order ID should be null for non-matching records");
        assertNull(recordWithoutOrder.getProduct(), "Product should be null for non-matching records");
        assertNull(recordWithoutOrder.getAmount(), "Amount should be null for non-matching records");
        
        // But customer columns should still be populated
        assertNotNull(recordWithoutOrder.getCustomerId(), "Customer ID should be populated even without orders");
        assertNotNull(recordWithoutOrder.getCustomerName(), "Customer name should be populated even without orders");
        assertNotNull(recordWithoutOrder.getCustomerEmail(), "Customer email should be populated even without orders");
    }
    
    @Test
    void shouldDemonstrateResultSetDifferencesBetweenJoinTypes() throws SQLException {
        // Given
        databaseSetup.createTablesWithTestData();
        JoinOperations joinOps = new JoinOperations(connection);
        
        // When
        List<JoinResult> innerJoinResults = joinOps.performInnerJoin();
        List<JoinResult> leftOuterJoinResults = joinOps.performLeftOuterJoin();
        
        // Then - verify different result set sizes
        assertEquals(2, innerJoinResults.size(), "Inner join should return 2 records");
        assertEquals(3, leftOuterJoinResults.size(), "Left outer join should return 3 records");
        
        // Then - verify inner join contains only matching records
        List<Integer> innerJoinCustomerIds = innerJoinResults.stream()
            .map(JoinResult::getCustomerId)
            .sorted()
            .collect(Collectors.toList());
        assertEquals(Arrays.asList(1, 2), innerJoinCustomerIds, "Inner join should only include customers 1 and 2");
        
        // Then - verify left outer join contains all customers
        List<Integer> leftOuterJoinCustomerIds = leftOuterJoinResults.stream()
            .map(JoinResult::getCustomerId)
            .sorted()
            .collect(Collectors.toList());
        assertEquals(Arrays.asList(1, 2, 3), leftOuterJoinCustomerIds, "Left outer join should include all customers 1, 2, and 3");
        
        // Then - verify inner join has no null order values
        boolean innerJoinHasNullOrders = innerJoinResults.stream()
            .anyMatch(result -> result.getOrderId() == null);
        assertFalse(innerJoinHasNullOrders, "Inner join should have no null order values");
        
        // Then - verify left outer join has exactly one null order value (Bob Wilson)
        long leftOuterJoinNullOrderCount = leftOuterJoinResults.stream()
            .filter(result -> result.getOrderId() == null)
            .count();
        assertEquals(1, leftOuterJoinNullOrderCount, "Left outer join should have exactly 1 null order value");
        
        // Then - verify the specific difference: Bob Wilson appears in left outer join but not inner join
        boolean bobInInnerJoin = innerJoinResults.stream()
            .anyMatch(result -> result.getCustomerId() == 3);
        boolean bobInLeftOuterJoin = leftOuterJoinResults.stream()
            .anyMatch(result -> result.getCustomerId() == 3);
        
        assertFalse(bobInInnerJoin, "Bob Wilson should NOT be in inner join results");
        assertTrue(bobInLeftOuterJoin, "Bob Wilson SHOULD be in left outer join results");
        
        // Then - verify matching records have identical data in both joins
        for (JoinResult innerResult : innerJoinResults) {
            JoinResult leftOuterResult = leftOuterJoinResults.stream()
                .filter(result -> result.getCustomerId() == innerResult.getCustomerId())
                .findFirst()
                .orElseThrow(() -> new AssertionError("Matching customer should exist in left outer join"));
            
            assertEquals(innerResult.getCustomerId(), leftOuterResult.getCustomerId());
            assertEquals(innerResult.getCustomerName(), leftOuterResult.getCustomerName());
            assertEquals(innerResult.getCustomerEmail(), leftOuterResult.getCustomerEmail());
            assertEquals(innerResult.getOrderId(), leftOuterResult.getOrderId());
            assertEquals(innerResult.getProduct(), leftOuterResult.getProduct());
            assertEquals(innerResult.getAmount(), leftOuterResult.getAmount());
        }
    }
    
    @Test
    void shouldShowRecordCountDifferencesBetweenJoinTypes() throws SQLException {
        // Given
        databaseSetup.createTablesWithTestData();
        JoinOperations joinOps = new JoinOperations(connection);
        
        // When
        List<JoinResult> innerJoinResults = joinOps.performInnerJoin();
        List<JoinResult> leftOuterJoinResults = joinOps.performLeftOuterJoin();
        
        // Then - verify specific record counts
        assertEquals(2, innerJoinResults.size(), "Inner join should return exactly 2 records (only matching customers)");
        assertEquals(3, leftOuterJoinResults.size(), "Left outer join should return exactly 3 records (all customers)");
        
        // Then - verify the count difference is exactly 1 (Bob Wilson)
        int countDifference = leftOuterJoinResults.size() - innerJoinResults.size();
        assertEquals(1, countDifference, "Left outer join should return exactly 1 more record than inner join");
        
        // Then - verify count of records with orders is the same in both joins
        long innerJoinRecordsWithOrders = innerJoinResults.stream()
            .filter(result -> result.getOrderId() != null)
            .count();
        long leftOuterJoinRecordsWithOrders = leftOuterJoinResults.stream()
            .filter(result -> result.getOrderId() != null)
            .count();
        
        assertEquals(innerJoinRecordsWithOrders, leftOuterJoinRecordsWithOrders, 
            "Both joins should have the same count of records with orders");
        assertEquals(2, innerJoinRecordsWithOrders, "Should have exactly 2 records with orders in both joins");
        
        // Then - verify left outer join has additional records without orders
        long leftOuterJoinRecordsWithoutOrders = leftOuterJoinResults.stream()
            .filter(result -> result.getOrderId() == null)
            .count();
        
        assertEquals(1, leftOuterJoinRecordsWithoutOrders, 
            "Left outer join should have exactly 1 record without orders (Bob Wilson)");
        
        // Then - verify inner join has no records without orders
        long innerJoinRecordsWithoutOrders = innerJoinResults.stream()
            .filter(result -> result.getOrderId() == null)
            .count();
        
        assertEquals(0, innerJoinRecordsWithoutOrders, 
            "Inner join should have 0 records without orders");
        
        // Then - demonstrate the mathematical relationship
        assertEquals(leftOuterJoinRecordsWithOrders + leftOuterJoinRecordsWithoutOrders, 
            leftOuterJoinResults.size(), 
            "Left outer join total should equal records with orders + records without orders");
        
        assertEquals(innerJoinRecordsWithOrders, innerJoinResults.size(), 
            "Inner join total should equal records with orders (no records without orders)");
    }
    
    @Test
    void shouldIdentifyRecordsThatAppearInLeftJoinButNotInnerJoin() throws SQLException {
        // Given
        databaseSetup.createTablesWithTestData();
        JoinOperations joinOps = new JoinOperations(connection);
        
        // When
        List<JoinResult> innerJoinResults = joinOps.performInnerJoin();
        List<JoinResult> leftOuterJoinResults = joinOps.performLeftOuterJoin();
        
        // Get customer IDs from each join
        List<Integer> innerJoinCustomerIds = innerJoinResults.stream()
            .map(JoinResult::getCustomerId)
            .collect(Collectors.toList());
        
        List<Integer> leftOuterJoinCustomerIds = leftOuterJoinResults.stream()
            .map(JoinResult::getCustomerId)
            .collect(Collectors.toList());
        
        // Then - identify records that appear in left outer join but not in inner join
        List<Integer> onlyInLeftOuterJoin = leftOuterJoinCustomerIds.stream()
            .filter(customerId -> !innerJoinCustomerIds.contains(customerId))
            .collect(Collectors.toList());
        
        assertEquals(1, onlyInLeftOuterJoin.size(), "Should have exactly 1 customer only in left outer join");
        assertEquals(3, onlyInLeftOuterJoin.get(0).intValue(), "Customer 3 (Bob Wilson) should be the only customer in left join but not inner join");
        
        // Then - verify this specific record and its characteristics
        JoinResult bobWilsonRecord = leftOuterJoinResults.stream()
            .filter(result -> result.getCustomerId() == 3)
            .findFirst()
            .orElseThrow(() -> new AssertionError("Bob Wilson should be in left outer join"));
        
        assertEquals(3, bobWilsonRecord.getCustomerId());
        assertEquals("Bob Wilson", bobWilsonRecord.getCustomerName());
        assertEquals("bob@example.com", bobWilsonRecord.getCustomerEmail());
        
        // Verify why this record doesn't appear in inner join (no orders)
        assertNull(bobWilsonRecord.getOrderId(), "Bob Wilson has no orders, hence excluded from inner join");
        assertNull(bobWilsonRecord.getProduct(), "No product for Bob Wilson");
        assertNull(bobWilsonRecord.getAmount(), "No amount for Bob Wilson");
        
        // Then - verify all records in inner join also appear in left outer join
        List<Integer> onlyInInnerJoin = innerJoinCustomerIds.stream()
            .filter(customerId -> !leftOuterJoinCustomerIds.contains(customerId))
            .collect(Collectors.toList());
        
        assertEquals(0, onlyInInnerJoin.size(), "No records should appear only in inner join (inner join is subset of left outer join)");
        
        // Then - verify the mathematical relationship: left outer join = inner join + additional records
        assertEquals(innerJoinResults.size() + onlyInLeftOuterJoin.size(), 
            leftOuterJoinResults.size(), 
            "Left outer join size should equal inner join size plus records only in left outer join");
        
        // Then - demonstrate the specific use case: finding customers without orders
        List<JoinResult> customersWithoutOrders = leftOuterJoinResults.stream()
            .filter(result -> result.getOrderId() == null)
            .collect(Collectors.toList());
        
        assertEquals(onlyInLeftOuterJoin.size(), customersWithoutOrders.size(), 
            "Records only in left outer join should be exactly the customers without orders");
        
        assertEquals("Bob Wilson", customersWithoutOrders.get(0).getCustomerName(), 
            "Bob Wilson should be identified as a customer without orders");
    }
    
    @Test
    void shouldHandleEmptyTablesCorrectly() throws SQLException {
        // Given - create empty tables (no test data)
        Statement stmt = connection.createStatement();
        
        // Create empty customers table
        stmt.execute("CREATE TABLE customers (" +
            "id INTEGER PRIMARY KEY, " +
            "name TEXT NOT NULL, " +
            "email TEXT" +
            ")");
        
        // Create empty orders table
        stmt.execute("CREATE TABLE orders (" +
            "id INTEGER PRIMARY KEY, " +
            "customer_id INTEGER, " +
            "product TEXT NOT NULL, " +
            "amount DECIMAL(10,2)" +
            ")");
        
        stmt.close();
        
        JoinOperations joinOps = new JoinOperations(connection);
        
        // When
        List<JoinResult> innerJoinResults = joinOps.performInnerJoin();
        List<JoinResult> leftOuterJoinResults = joinOps.performLeftOuterJoin();
        
        // Then - both joins should return empty results
        assertEquals(0, innerJoinResults.size(), "Inner join should return empty list for empty tables");
        assertEquals(0, leftOuterJoinResults.size(), "Left outer join should return empty list for empty tables");
        
        // Then - verify results are actual empty lists, not null
        assertNotNull(innerJoinResults, "Inner join should return empty list, not null");
        assertNotNull(leftOuterJoinResults, "Left outer join should return empty list, not null");
        
        // Then - verify both lists are truly empty
        assertTrue(innerJoinResults.isEmpty(), "Inner join result list should be empty");
        assertTrue(leftOuterJoinResults.isEmpty(), "Left outer join result list should be empty");
        
        // Then - verify no exceptions are thrown and operations complete successfully
        // (if we get here, the operations completed without throwing exceptions)
        assertTrue(true, "Join operations should complete successfully with empty tables");
    }
    
    @Test
    void shouldHandleTablesWithNoMatchingRecords() throws SQLException {
        // Given - create tables with data but no matching records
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
        
        // Insert customers with IDs 1, 2, 3
        stmt.execute("INSERT INTO customers (id, name, email) VALUES (1, 'Alice Brown', 'alice@example.com')");
        stmt.execute("INSERT INTO customers (id, name, email) VALUES (2, 'Charlie Davis', 'charlie@example.com')");
        stmt.execute("INSERT INTO customers (id, name, email) VALUES (3, 'Diana Evans', 'diana@example.com')");
        
        // Insert orders with customer_ids 10, 11, 12 (no matching customers)
        stmt.execute("INSERT INTO orders (id, customer_id, product, amount) VALUES (1, 10, 'Monitor', 299.99)");
        stmt.execute("INSERT INTO orders (id, customer_id, product, amount) VALUES (2, 11, 'Keyboard', 89.99)");
        stmt.execute("INSERT INTO orders (id, customer_id, product, amount) VALUES (3, 12, 'Mouse', 39.99)");
        
        stmt.close();
        
        JoinOperations joinOps = new JoinOperations(connection);
        
        // When
        List<JoinResult> innerJoinResults = joinOps.performInnerJoin();
        List<JoinResult> leftOuterJoinResults = joinOps.performLeftOuterJoin();
        
        // Then - inner join should return empty (no matching records)
        assertEquals(0, innerJoinResults.size(), "Inner join should return empty list when no records match");
        assertTrue(innerJoinResults.isEmpty(), "Inner join result should be empty");
        
        // Then - left outer join should return all customers with null order values
        assertEquals(3, leftOuterJoinResults.size(), "Left outer join should return all customers even with no matching orders");
        
        // Verify all customers are present
        List<String> customerNames = leftOuterJoinResults.stream()
            .map(JoinResult::getCustomerName)
            .sorted()
            .collect(Collectors.toList());
        assertEquals(Arrays.asList("Alice Brown", "Charlie Davis", "Diana Evans"), customerNames);
        
        // Verify all customers have null order values
        for (JoinResult result : leftOuterJoinResults) {
            assertNotNull(result.getCustomerId(), "Customer ID should not be null");
            assertNotNull(result.getCustomerName(), "Customer name should not be null");
            assertNotNull(result.getCustomerEmail(), "Customer email should not be null");
            
            assertNull(result.getOrderId(), "Order ID should be null for non-matching records");
            assertNull(result.getProduct(), "Product should be null for non-matching records");
            assertNull(result.getAmount(), "Amount should be null for non-matching records");
        }
        
        // Then - demonstrate the key difference in this edge case
        long leftOuterJoinNullOrders = leftOuterJoinResults.stream()
            .filter(result -> result.getOrderId() == null)
            .count();
        
        assertEquals(3, leftOuterJoinNullOrders, "All left outer join records should have null order values");
        assertEquals(leftOuterJoinResults.size(), leftOuterJoinNullOrders, "All records in left outer join should have null orders in this scenario");
        
        // Verify operations complete successfully without exceptions
        assertNotNull(innerJoinResults, "Inner join should return empty list, not null");
        assertNotNull(leftOuterJoinResults, "Left outer join should return valid list, not null");
    }
    
    @Test
    void shouldHandleDuplicateKeysProperly() throws SQLException {
        // Given - create tables with duplicate keys (multiple orders per customer)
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
        
        // Insert customers
        stmt.execute("INSERT INTO customers (id, name, email) VALUES (1, 'John Doe', 'john@example.com')");
        stmt.execute("INSERT INTO customers (id, name, email) VALUES (2, 'Jane Smith', 'jane@example.com')");
        stmt.execute("INSERT INTO customers (id, name, email) VALUES (3, 'Bob Johnson', 'bob@example.com')");
        
        // Insert multiple orders for some customers (duplicate customer_ids)
        stmt.execute("INSERT INTO orders (id, customer_id, product, amount) VALUES (1, 1, 'Laptop', 999.99)");
        stmt.execute("INSERT INTO orders (id, customer_id, product, amount) VALUES (2, 1, 'Mouse', 25.99)");
        stmt.execute("INSERT INTO orders (id, customer_id, product, amount) VALUES (3, 1, 'Keyboard', 75.99)");
        stmt.execute("INSERT INTO orders (id, customer_id, product, amount) VALUES (4, 2, 'Monitor', 299.99)");
        stmt.execute("INSERT INTO orders (id, customer_id, product, amount) VALUES (5, 2, 'Webcam', 89.99)");
        // Customer 3 has no orders to test mixed scenarios
        
        stmt.close();
        
        JoinOperations joinOps = new JoinOperations(connection);
        
        // When
        List<JoinResult> innerJoinResults = joinOps.performInnerJoin();
        List<JoinResult> leftOuterJoinResults = joinOps.performLeftOuterJoin();
        
        // Then - inner join should return all matching records (5 records total)
        assertEquals(5, innerJoinResults.size(), "Inner join should return one record for each order-customer match");
        
        // Verify customer 1 appears 3 times (3 orders)
        long johnDoeInnerCount = innerJoinResults.stream()
            .filter(result -> "John Doe".equals(result.getCustomerName()))
            .count();
        assertEquals(3, johnDoeInnerCount, "John Doe should appear 3 times in inner join (3 orders)");
        
        // Verify customer 2 appears 2 times (2 orders)
        long janeSmithInnerCount = innerJoinResults.stream()
            .filter(result -> "Jane Smith".equals(result.getCustomerName()))
            .count();
        assertEquals(2, janeSmithInnerCount, "Jane Smith should appear 2 times in inner join (2 orders)");
        
        // Verify customer 3 does not appear (no orders)
        long bobJohnsonInnerCount = innerJoinResults.stream()
            .filter(result -> "Bob Johnson".equals(result.getCustomerName()))
            .count();
        assertEquals(0, bobJohnsonInnerCount, "Bob Johnson should not appear in inner join (no orders)");
        
        // Then - left outer join should return all customers plus their orders (6 records total)
        assertEquals(6, leftOuterJoinResults.size(), "Left outer join should return all customer-order combinations plus customers with no orders");
        
        // Verify customer 1 appears 3 times in left outer join
        long johnDoeLeftCount = leftOuterJoinResults.stream()
            .filter(result -> "John Doe".equals(result.getCustomerName()))
            .count();
        assertEquals(3, johnDoeLeftCount, "John Doe should appear 3 times in left outer join (3 orders)");
        
        // Verify customer 2 appears 2 times in left outer join
        long janeSmithLeftCount = leftOuterJoinResults.stream()
            .filter(result -> "Jane Smith".equals(result.getCustomerName()))
            .count();
        assertEquals(2, janeSmithLeftCount, "Jane Smith should appear 2 times in left outer join (2 orders)");
        
        // Verify customer 3 appears 1 time with null order values
        long bobJohnsonLeftCount = leftOuterJoinResults.stream()
            .filter(result -> "Bob Johnson".equals(result.getCustomerName()))
            .count();
        assertEquals(1, bobJohnsonLeftCount, "Bob Johnson should appear 1 time in left outer join (customer with no orders)");
        
        // Verify Bob Johnson has null order values
        JoinResult bobResult = leftOuterJoinResults.stream()
            .filter(result -> "Bob Johnson".equals(result.getCustomerName()))
            .findFirst()
            .orElse(null);
        
        assertNotNull(bobResult, "Bob Johnson should be found in left outer join results");
        assertNotNull(bobResult.getCustomerId(), "Bob's customer ID should not be null");
        assertEquals("Bob Johnson", bobResult.getCustomerName(), "Customer name should be Bob Johnson");
        assertEquals("bob@example.com", bobResult.getCustomerEmail(), "Customer email should match");
        assertNull(bobResult.getOrderId(), "Bob's order ID should be null");
        assertNull(bobResult.getProduct(), "Bob's product should be null");
        assertNull(bobResult.getAmount(), "Bob's amount should be null");
        
        // Verify all John Doe records have valid order data
        List<JoinResult> johnResults = leftOuterJoinResults.stream()
            .filter(result -> "John Doe".equals(result.getCustomerName()))
            .collect(Collectors.toList());
        
        for (JoinResult result : johnResults) {
            assertNotNull(result.getOrderId(), "John's order ID should not be null");
            assertNotNull(result.getProduct(), "John's product should not be null");
            assertNotNull(result.getAmount(), "John's amount should not be null");
        }
        
        // Verify products for John Doe
        List<String> johnProducts = johnResults.stream()
            .map(JoinResult::getProduct)
            .sorted()
            .collect(Collectors.toList());
        assertEquals(Arrays.asList("Keyboard", "Laptop", "Mouse"), johnProducts, "John should have all three products");
        
        // Then - demonstrate the key difference with duplicate keys
        assertEquals(1, leftOuterJoinResults.size() - innerJoinResults.size(), 
            "Left outer join should have exactly 1 more record than inner join (Bob with no orders)");
    }
}
