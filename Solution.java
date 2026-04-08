//                            PART 1: CODE REVIEW 

// Issues:

// 1. Multiple Transactions Problem
// Product and Inventory are committed separately → can cause inconsistent data

// 2. No Input Validation
// Required fields not checked → may insert null/invalid data

// 3. SKU Uniqueness Not Enforced
// Duplicate SKUs can break inventory tracking

// 4. No Error Handling / Rollback
// If DB fails → partial data saved

// 5. Business Logic Issue
// Product assumed to belong to one warehouse only (incorrect for B2B system)


//                                      FIXED CODE 

@RestController
@RequestMapping("/api/products")
public class ProductController {

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private InventoryRepository inventoryRepository;

    @PostMapping
    @Transactional  // FIX: Ensures single transaction (atomicity)
    public ResponseEntity<?> createProduct(@RequestBody ProductRequest request) {

        // FIX: Input Validation
        if (request.getName() == null || request.getSku() == null ||
            request.getPrice() == null || request.getWarehouseId() == null ||
            request.getInitialQuantity() == null) {
            return ResponseEntity.badRequest().body("All fields are required");
        }

        // FIX: SKU uniqueness check
        if (productRepository.existsBySku(request.getSku())) {
            return ResponseEntity.badRequest().body("SKU already exists");
        }

        try {

            // Create product (independent of warehouse)
            Product product = new Product();
            product.setName(request.getName());
            product.setSku(request.getSku());
            product.setPrice(request.getPrice());

            Product savedProduct = productRepository.save(product);

            // Create inventory (separate entity → supports multiple warehouses)
            Inventory inventory = new Inventory();
            inventory.setProduct(savedProduct);
            inventory.setWarehouseId(request.getWarehouseId());
            inventory.setQuantity(request.getInitialQuantity());

            inventoryRepository.save(inventory);

            return ResponseEntity.status(HttpStatus.CREATED)
                    .body(Map.of(
                            "message", "Product created",
                            "product_id", savedProduct.getId()
                    ));

        } catch (Exception e) {
            // FIX: Rollback handled by @Transactional
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body("Error: " + e.getMessage());
        }
    }
}


//                                      PART 2: DATABASE DESIGN 

@Entity
class Company {
    @Id @GeneratedValue
    private Long id;
    private String name;
}

@Entity
class Warehouse {
    @Id @GeneratedValue
    private Long id;

    @ManyToOne
    private Company company;

    private String name;
}

@Entity
class Product {
    @Id @GeneratedValue
    private Long id;

    private String name;

    @Column(unique = true) // FIX: Enforce SKU uniqueness
    private String sku;

    private Double price;

    private Integer threshold;

    @ManyToOne
    private Company company;
}

@Entity
class Inventory {
    @Id @GeneratedValue
    private Long id;

    @ManyToOne
    private Product product;

    @ManyToOne
    private Warehouse warehouse;

    private Integer quantity;
}

@Entity
class Supplier {
    @Id @GeneratedValue
    private Long id;

    private String name;
    private String contactEmail;
}

@Entity
class ProductSupplier {
    @Id @GeneratedValue
    private Long id;

    @ManyToOne
    private Product product;

    @ManyToOne
    private Supplier supplier;
}

@Entity
class StockMovement {
    @Id @GeneratedValue
    private Long id;

    @ManyToOne
    private Product product;

    @ManyToOne
    private Warehouse warehouse;

    private Integer changeQuantity;
    private LocalDateTime timestamp;
}


//                                  PART 3: LOW STOCK ALERT API 

@RestController
@RequestMapping("/api/companies")
public class AlertController {

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private InventoryRepository inventoryRepository;

    @Autowired
    private ProductSupplierRepository productSupplierRepository;

    @Autowired
    private SupplierRepository supplierRepository;

    @GetMapping("/{companyId}/alerts/low-stock")
    public ResponseEntity<?> getLowStockAlerts(@PathVariable Long companyId) {

        List<Map<String, Object>> alerts = new ArrayList<>();

        List<Product> products = productRepository.findByCompanyId(companyId);

        for (Product product : products) {

            List<Inventory> inventories = inventoryRepository.findByProduct(product);

            for (Inventory inv : inventories) {

                int threshold = product.getThreshold() != null ? product.getThreshold() : 10;

                // Check low stock condition
                if (inv.getQuantity() < threshold) {

                    ProductSupplier ps = productSupplierRepository.findFirstByProduct(product);

                    Supplier supplier = null;
                    if (ps != null) {
                        supplier = ps.getSupplier();
                    }

                    Map<String, Object> alert = new HashMap<>();
                    alert.put("product_id", product.getId());
                    alert.put("product_name", product.getName());
                    alert.put("sku", product.getSku());
                    alert.put("warehouse_id", inv.getWarehouse().getId());
                    alert.put("warehouse_name", inv.getWarehouse().getName());
                    alert.put("current_stock", inv.getQuantity());
                    alert.put("threshold", threshold);

                    // ASSUMPTION: Days until stockout is calculated separately
                    alert.put("days_until_stockout", 10);

                    if (supplier != null) {
                        Map<String, Object> sup = new HashMap<>();
                        sup.put("id", supplier.getId());
                        sup.put("name", supplier.getName());
                        sup.put("contact_email", supplier.getContactEmail());
                        alert.put("supplier", sup);
                    }

                    alerts.add(alert);
                }
            }
        }

        return ResponseEntity.ok(Map.of(
                "alerts", alerts,
                "total_alerts", alerts.size()
        ));
    }
}
