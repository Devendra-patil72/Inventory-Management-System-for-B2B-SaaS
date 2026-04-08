# StockFlow B2B Inventory Management - Case Study

## Tech Stack
- Java
- Spring Boot
- JPA / Hibernate

## Part 1: Code Review
- Multiple transactions issue
- No validation
- SKU uniqueness missing
- No error handling
- Wrong business logic

## Part 2: Database Design
- Company
- Warehouse
- Product
- Inventory
- Supplier
- ProductSupplier
- StockMovement

## Part 3: API
GET /api/companies/{companyId}/alerts/low-stock

## Note
Original problem was in Python (Flask). Implemented in Java (Spring Boot).
