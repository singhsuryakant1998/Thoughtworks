# JOI Energy - Practical Fixes & Implementation Guide

## Quick Reference: 5 Most Important Fixes

### Fix 1: Handle Single Reading Edge Case (CRITICAL)

**Current Code - CRASHES:**
```java
private BigDecimal calculateTimeElapsed(List<ElectricityReading> electricityReadings) {
    ElectricityReading first = electricityReadings.stream()
        .min(Comparator.comparing(ElectricityReading::time))
        .get();  // ❌ NoSuchElementException if empty
    
    ElectricityReading last = electricityReadings.stream()
        .max(Comparator.comparing(ElectricityReading::time))
        .get();  // ❌ NoSuchElementException if empty
}
```

**Fixed Code:**
```java
private BigDecimal calculateTimeElapsed(List<ElectricityReading> electricityReadings) {
    if (electricityReadings == null || electricityReadings.size() < 2) {
        throw new IllegalArgumentException(
            "At least 2 readings required to calculate time elapsed, got: " 
            + (electricityReadings == null ? 0 : electricityReadings.size())
        );
    }
    
    ElectricityReading first = electricityReadings.stream()
        .min(Comparator.comparing(ElectricityReading::time))
        .orElseThrow(() -> new IllegalStateException("No readings found"));
    
    ElectricityReading last = electricityReadings.stream()
        .max(Comparator.comparing(ElectricityReading::time))
        .orElseThrow(() -> new IllegalStateException("No readings found"));
    
    long durationSeconds = Duration.between(first.time(), last.time()).getSeconds();
    if (durationSeconds == 0) {
        throw new IllegalArgumentException("All readings have same timestamp");
    }
    
    return BigDecimal.valueOf(durationSeconds / 3600.0);
}
```

**What changed:**
- ✅ Validates minimum 2 readings before processing
- ✅ Uses `.orElseThrow()` with clear error message
- ✅ Checks for zero duration (same timestamp readings)
- ✅ Throws IllegalArgumentException (not generic exception)

---

### Fix 2: Make Shared State Thread-Safe (CRITICAL)

**Current Code - NOT THREAD SAFE:**
```java
@Configuration
public class SeedingApplicationDataConfiguration {
    @Bean
    public Map<String, List<ElectricityReading>> perMeterElectricityReadings() {
        final Map<String, List<ElectricityReading>> readings = new HashMap<>();  // ❌
        // ...
        return readings;  // Shared mutable state!
    }
}
```

**Fixed Code:**
```java
@Configuration
public class SeedingApplicationDataConfiguration {
    @Bean
    public Map<String, List<ElectricityReading>> perMeterElectricityReadings() {
        // Use ConcurrentHashMap for thread-safe access
        final Map<String, List<ElectricityReading>> readings = new ConcurrentHashMap<>();
        final ElectricityReadingsGenerator electricityReadingsGenerator = new ElectricityReadingsGenerator();
        
        smartMeterToPricePlanAccounts()
                .keySet()
                .forEach(smartMeterId -> readings.put(smartMeterId, 
                    // Use unmodifiable list to prevent concurrent modifications
                    Collections.unmodifiableList(
                        electricityReadingsGenerator.generate(20)
                    )
                ));
        return readings;
    }
}
```

**What changed:**
- ✅ Use `ConcurrentHashMap` instead of `HashMap`
- ✅ Wrap lists as unmodifiable to prevent external modifications
- ✅ No race conditions on concurrent access

---

### Fix 3: Add Proper Error Handling with Logging (HIGH)

**Current Code - NO ERROR DETAILS:**
```java
@PostMapping("/store")
public ResponseEntity storeReadings(@RequestBody MeterReadings meterReadings) {
    if (!isMeterReadingsValid(meterReadings)) {
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
    }
    meterReadingService.storeReadings(meterReadings.smartMeterId(), meterReadings.electricityReadings());
    return ResponseEntity.ok().build();
}
```

**Fixed Code:**
```java
@Slf4j
@RestController
@RequestMapping("/readings")
public class MeterReadingController {

    private static final String METER_ID_PATTERN = "^[a-zA-Z0-9-]{1,50}$";
    
    @PostMapping("/store")
    public ResponseEntity<ApiError> storeReadings(@RequestBody MeterReadings meterReadings) {
        log.info("Storing readings for meter: {}", 
            meterReadings != null ? meterReadings.smartMeterId() : "null");
        
        try {
            // Validate input
            if (meterReadings == null) {
                log.warn("Received null MeterReadings");
                return ResponseEntity
                    .badRequest()
                    .body(new ApiError("INVALID_REQUEST", "Request body cannot be null"));
            }
            
            if (!isMeterReadingsValid(meterReadings)) {
                log.warn("Invalid meter readings: smartMeterId={}, readingsCount={}", 
                    meterReadings.smartMeterId(),
                    meterReadings.electricityReadings() != null ? meterReadings.electricityReadings().size() : 0
                );
                return ResponseEntity
                    .badRequest()
                    .body(new ApiError(
                        "INVALID_METER_READINGS",
                        "Meter ID must not be empty and readings must not be empty"
                    ));
            }
            
            // Store readings
            meterReadingService.storeReadings(
                meterReadings.smartMeterId(), 
                meterReadings.electricityReadings()
            );
            
            log.info("Successfully stored {} readings for meter: {}", 
                meterReadings.electricityReadings().size(),
                meterReadings.smartMeterId()
            );
            
            return ResponseEntity.ok().build();
            
        } catch (IllegalArgumentException e) {
            log.warn("Validation error: {}", e.getMessage());
            return ResponseEntity
                .badRequest()
                .body(new ApiError("VALIDATION_ERROR", e.getMessage()));
                
        } catch (Exception e) {
            log.error("Unexpected error storing readings", e);
            return ResponseEntity
                .status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(new ApiError(
                    "INTERNAL_ERROR",
                    "An unexpected error occurred while storing readings"
                ));
        }
    }

    private boolean isMeterReadingsValid(MeterReadings meterReadings) {
        if (meterReadings == null) {
            return false;
        }
        
        String smartMeterId = meterReadings.smartMeterId();
        List<ElectricityReading> electricityReadings = meterReadings.electricityReadings();
        
        // All validations must pass
        return smartMeterId != null 
            && !smartMeterId.isEmpty()
            && smartMeterId.matches(METER_ID_PATTERN)  // Add format validation
            && electricityReadings != null 
            && !electricityReadings.isEmpty()
            && electricityReadings.size() <= 10000;  // Prevent DOS
    }
}

// Error response DTO
@Data
@AllArgsConstructor
@JsonSerialize
public class ApiError {
    private String error;
    private String message;
    private long timestamp = System.currentTimeMillis();
}
```

**What changed:**
- ✅ Added logging at each step
- ✅ Proper HTTP status codes (400 for validation, 500 for server errors)
- ✅ Structured error response (JSON) instead of empty body
- ✅ Clear error messages to clients
- ✅ Input validation with regex pattern
- ✅ DOS protection (max 10K readings per request)

---

### Fix 4: Add Health Check & Metrics (OBSERVABILITY)

**Add to build.gradle.kts:**
```kotlin
dependencies {
    implementation("org.springframework.boot:spring-boot-starter-actuator")
    implementation("io.micrometer:micrometer-core")
}
```

**Add to application.yml (or application.properties):**
```yaml
management:
  endpoints:
    web:
      exposure:
        include: health,metrics,info
  endpoint:
    health:
      show-details: always
  metrics:
    export:
      simple:
        enabled: true
```

**Create a health indicator:**
```java
@Component
@Slf4j
public class MeterReadingHealthIndicator extends AbstractHealthIndicator {

    private final MeterReadingService meterReadingService;

    public MeterReadingHealthIndicator(MeterReadingService meterReadingService) {
        this.meterReadingService = meterReadingService;
    }

    @Override
    protected void doHealthCheck(Health.Builder builder) {
        try {
            // Check if system can process readings
            int meterCount = meterReadingService.getMeterCount();
            
            if (meterCount == 0) {
                log.warn("No meters configured");
                builder.down().withDetail("reason", "No meters found");
            } else {
                builder.up()
                    .withDetail("meterCount", meterCount)
                    .withDetail("status", "Ready to accept readings");
            }
        } catch (Exception e) {
            log.error("Health check failed", e);
            builder.down().withException(e);
        }
    }
}
```

**Add metrics to service:**
```java
@Slf4j
@Service
public class MeterReadingService {

    private final Map<String, List<ElectricityReading>> meterAssociatedReadings;
    private final MeterRegistry meterRegistry;

    public MeterReadingService(
        Map<String, List<ElectricityReading>> meterAssociatedReadings,
        MeterRegistry meterRegistry
    ) {
        this.meterAssociatedReadings = new ConcurrentHashMap<>(meterAssociatedReadings);
        this.meterRegistry = meterRegistry;
        
        // Create gauges for monitoring
        Gauge.builder("meter.readings.total", 
            () -> meterAssociatedReadings.values().stream().mapToInt(List::size).sum())
            .description("Total readings stored across all meters")
            .register(meterRegistry);
    }

    public Optional<List<ElectricityReading>> getReadings(String smartMeterId) {
        Timer.Sample sample = Timer.start(meterRegistry);
        
        try {
            log.debug("Fetching readings for meter: {}", smartMeterId);
            
            Optional<List<ElectricityReading>> readings = 
                Optional.ofNullable(meterAssociatedReadings.get(smartMeterId));
            
            if (readings.isEmpty()) {
                log.warn("No readings found for meter: {}", smartMeterId);
                meterRegistry.counter("meter.readings.not_found").increment();
            } else {
                log.info("Retrieved {} readings for meter: {}", 
                    readings.get().size(), smartMeterId);
                meterRegistry.counter("meter.readings.retrieved").increment();
            }
            
            return readings;
            
        } finally {
            sample.stop(Timer.builder("meter.readings.fetch.time")
                .publishPercentiles(0.5, 0.95, 0.99)
                .register(meterRegistry));
        }
    }

    public int getMeterCount() {
        return meterAssociatedReadings.size();
    }
}
```

**What changed:**
- ✅ `/actuator/health` endpoint for Kubernetes readiness checks
- ✅ Metrics for request timing, success/failure counts
- ✅ Gauges for monitoring system state
- ✅ Structured logging with proper levels

---

### Fix 5: Handle Null Price Plan ID (HIGH)

**Current Code - RETURNS NULL:**
```java
@GetMapping("/compare-all/{smartMeterId}")
public ResponseEntity<Map<String, Object>> calculatedCostForEachPricePlan(@PathVariable String smartMeterId) {
    String pricePlanId = accountService.getPricePlanIdForSmartMeterId(smartMeterId);  // ❌ Can be null
    Optional<Map<String, BigDecimal>> consumptionsForPricePlans =
            pricePlanService.getConsumptionCostOfElectricityReadingsForEachPricePlan(smartMeterId);

    if (!consumptionsForPricePlans.isPresent()) {
        return ResponseEntity.notFound().build();
    }
    // ... null pricePlanId used below
}
```

**Fixed Code:**
```java
@Slf4j
@RestController
@RequestMapping("/price-plans")
public class PricePlanComparatorController {

    public final static String PRICE_PLAN_ID_KEY = "pricePlanId";
    public final static String PRICE_PLAN_COMPARISONS_KEY = "pricePlanComparisons";
    
    private final PricePlanService pricePlanService;
    private final AccountService accountService;

    public PricePlanComparatorController(
        PricePlanService pricePlanService, 
        AccountService accountService
    ) {
        this.pricePlanService = pricePlanService;
        this.accountService = accountService;
    }

    @GetMapping("/compare-all/{smartMeterId}")
    public ResponseEntity<Map<String, Object>> calculatedCostForEachPricePlan(
            @PathVariable String smartMeterId) {
        
        log.info("Calculating cost for all price plans for meter: {}", smartMeterId);
        
        // Step 1: Validate meter exists and has price plan
        String pricePlanId = accountService.getPricePlanIdForSmartMeterId(smartMeterId);
        if (pricePlanId == null) {
            log.warn("No price plan found for meter: {}", smartMeterId);
            return ResponseEntity.notFound().build();
        }
        
        // Step 2: Get consumption costs
        Optional<Map<String, BigDecimal>> consumptionsForPricePlans =
                pricePlanService.getConsumptionCostOfElectricityReadingsForEachPricePlan(smartMeterId);

        if (!consumptionsForPricePlans.isPresent()) {
            log.warn("No readings found for meter: {}", smartMeterId);
            return ResponseEntity.notFound().build();
        }
        
        // Step 3: Build response
        Map<String, Object> pricePlanComparisons = new HashMap<>();
        pricePlanComparisons.put(PRICE_PLAN_ID_KEY, pricePlanId);
        pricePlanComparisons.put(PRICE_PLAN_COMPARISONS_KEY, consumptionsForPricePlans.get());
        
        log.info("Successfully calculated price plans for meter: {}", smartMeterId);
        return ResponseEntity.ok(pricePlanComparisons);
    }

    @GetMapping("/recommend/{smartMeterId}")
    public ResponseEntity<List<Map.Entry<String, BigDecimal>>> recommendCheapestPricePlans(
            @PathVariable String smartMeterId,
            @RequestParam(value = "limit", required = false) Integer limit) {
        
        log.info("Recommending price plans for meter: {}, limit: {}", smartMeterId, limit);
        
        // Validate limit parameter
        if (limit != null && (limit <= 0 || limit > 100)) {
            log.warn("Invalid limit: {}", limit);
            return ResponseEntity.badRequest().build();
        }
        
        // Get consumption for all price plans
        Optional<Map<String, BigDecimal>> consumptionsForPricePlans =
                pricePlanService.getConsumptionCostOfElectricityReadingsForEachPricePlan(smartMeterId);

        if (!consumptionsForPricePlans.isPresent()) {
            log.warn("No readings found for meter: {}", smartMeterId);
            return ResponseEntity.notFound().build();
        }

        // Sort by cost (cheapest first)
        List<Map.Entry<String, BigDecimal>> recommendations = 
            new ArrayList<>(consumptionsForPricePlans.get().entrySet());
        recommendations.sort(Comparator.comparing(Map.Entry<String, BigDecimal>::getValue));
        
        // Apply limit
        if (limit != null && limit < recommendations.size()) {
            recommendations = recommendations.subList(0, limit);
        }
        
        log.info("Recommended {} price plans for meter: {}", recommendations.size(), smartMeterId);
        return ResponseEntity.ok(recommendations);
    }
}
```

**What changed:**
- ✅ Validates price plan ID is not null before using
- ✅ Returns 404 if meter or readings not found
- ✅ Validates limit parameter (no negative or huge values)
- ✅ Clear logging at each step

---

## Testing Additions

Add these test cases to find edge case bugs:

```java
@SpringBootTest
class MeterReadingServiceEdgeCasesTest {

    @Autowired
    private MeterReadingService meterReadingService;

    @Test
    void shouldThrowExceptionForSingleReading() {
        String meterId = "test-meter";
        meterReadingService.storeReadings(meterId, Collections.singletonList(
            new ElectricityReading(Instant.now(), BigDecimal.TEN)
        ));

        // This should NOT crash - should return error or handle gracefully
        assertThrows(IllegalArgumentException.class, () -> {
            meterReadingService.getReadings(meterId);  // Or via controller
        });
    }

    @Test
    void shouldHandleConcurrentStoreOperations() throws InterruptedException {
        String meterId = "concurrent-meter";
        int threadCount = 10;
        ExecutorService executor = Executors.newFixedThreadPool(threadCount);

        for (int i = 0; i < threadCount; i++) {
            executor.submit(() -> {
                meterReadingService.storeReadings(meterId, Collections.singletonList(
                    new ElectricityReading(Instant.now(), BigDecimal.ONE)
                ));
            });
        }

        executor.shutdown();
        assertTrue(executor.awaitTermination(5, TimeUnit.SECONDS));

        // Verify all data was stored
        List<ElectricityReading> readings = meterReadingService.getReadings(meterId).orElse(List.of());
        assertEquals(threadCount, readings.size(), "All concurrent writes should succeed");
    }

    @Test
    void shouldNotAcceptNegativeLimit() {
        ResponseEntity<String> response = restTemplate.getForEntity(
            "/price-plans/recommend/smart-meter-0?limit=-5",
            String.class
        );
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    }
}
```

---

## Monitoring Queries (Prometheus)

After deploying with metrics, use these Prometheus queries:

```promql
# Request rate
rate(http_requests_total[5m])

# Error rate
rate(http_requests_total{status=~"5.."}[5m])

# P95 latency
histogram_quantile(0.95, http_request_duration_seconds_bucket)

# Total readings stored
meter_readings_total

# Readings not found (potential customer issues)
rate(meter_readings_not_found[5m])
```

---

## Deployment Checklist

Before deploying to production:

- [ ] All edge case tests passing
- [ ] No null pointer exceptions possible
- [ ] Logging enabled and structured
- [ ] Health check endpoint working
- [ ] Metrics being collected
- [ ] Database persistence implemented (not in-memory)
- [ ] Authentication/authorization added
- [ ] Rate limiting configured
- [ ] Load testing passed (>100 concurrent users)
- [ ] Error handling complete (no 500 errors for user mistakes)
- [ ] Documentation updated with error codes
- [ ] Runbook created for common issues

---
