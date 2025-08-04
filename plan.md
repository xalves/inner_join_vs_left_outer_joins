# Inner Join vs Left Outer Join Comparison Project

## Objective
Demonstrate the differences between INNER JOIN and LEFT OUTER JOIN through practical examples and tests.

## Test Plan (TDD Approach)

### Phase 1: Basic Data Setup
- [x] Test: Should create sample tables with test data
- [x] Test: Should verify table structure and data integrity

### Phase 2: Inner Join Implementation
- [x] Test: Should perform inner join on matching records
- [x] Test: Should exclude non-matching records from left table
- [x] Test: Should exclude non-matching records from right table
- [x] Test: Should return correct column structure for inner join

### Phase 3: Left Outer Join Implementation  
- [x] Test: Should perform left outer join including all left table records
- [x] Test: Should include matching records from right table
- [x] Test: Should show NULL values for non-matching right table columns
- [x] Test: Should return correct column structure for left outer join

### Phase 4: Comparison and Analysis
- [x] Test: Should demonstrate result set differences between join types
- [x] Test: Should show record count differences between join types
- [x] Test: Should identify records that appear in left join but not inner join

### Phase 5: Edge Cases
- [x] Test: Should handle empty tables correctly
- [x] Test: Should handle tables with no matching records
- [x] Test: Should handle duplicate keys properly

## Implementation Notes
- Use Java to implement this. You may use other technologies but tests should be written in Java
- Create sample data representing realistic scenarios (e.g., customers and orders)
- Focus on clear, demonstrable differences
- Include performance considerations where relevant