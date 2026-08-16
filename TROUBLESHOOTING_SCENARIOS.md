# JOI Energy - Troubleshooting & Production Scenarios

## Interview Scenario Questions & Answers

These are questions you might be asked during the technical screen. Practice explaining your approach.

---

## 🚨 Scenario 1: "The API is suddenly returning 500 errors for half the requests"

### What could cause this?

1. **Thread safety issue** - Concurrent modifications to shared HashMap
2. **Memory pressure** - Out of memory from unbounded list growth
3. **Null pointer exceptions** - Single-reading cost calculation
4. **Resource exhaustion** - Database connection pool exhausted

### How would you troubleshoot?

**Step 1: Check the logs**
```bash
# You'd run this in the pod
tail -f /var/log/app.log | grep ERROR
```

**Problem:** But wait - there are no logs! That's the first issue.

**Step 2: Check application metrics**
```bash
# Query Prometheus
curl http://localhost:9090/api/v1/query?query=rate(http_requests_total{status="500"}[5m])
```

**Step 3: Add emergency logging**
```java
// Quick fix without redeployment
System.err.println("DEBUG: Thread " + Thread.currentThread().getName() 
    + " accessing meter: " + smartMeterId);
e.printStackTrace();  // Bad practice but helps in crisis
```

**Better solution: Deploy with proper logging and metrics FIRST**

### What's the root cause?

Most likely: **Thread safety issue**

```
Thread 1: GET /price-plans/compare-all/smart-meter-0
  ↓
  ConcurrentHashMap.get("smart-meter-0")
  ↓
  Returns ArrayList

Thread 2: POST /readings/store (for same meter)
  ↓
  ArrayList.addAll(newReadings)
  
Result: ConcurrentModificationException!
```

### How to fix?

```java
@Configuration
public class SeedingApplicationDataConfiguration {
    @Bean
    public Map<String, List<ElectricityReading>> perMeterElectricityReadings() {
        final Map<String, List<ElectricityReading>> readings = new ConcurrentHashMap<>();
        // Wrap lists as copy-on-write to prevent concurrent mod issues
        smartMeterToPricePlanAccounts().keySet().forEach(smartMeterId -> 
            readings.put(smartMeterId, new CopyOnWriteArrayList<>(
                new ElectricityReadingsGenerator().generate(20)
            ))
        );
        return readings;
    }
}
```

---

## 🚨 Scenario 2: "Memory usage climbs from 256MB to 2GB over a week"

### What's happening?

The `MeterReadingService` keeps appending readings to the same list without ever deleting or rotating them.

```
Day 1: 100 readings × 5 meters = 500 readings
Day 2: 200 readings × 5 meters = 1000 readings (no deletion)
Day 7: 700 readings × 5 meters = 3500 readings
Day 30: 3000 readings × 5 meters = 15,000 readings
Day 365: 36,500 readings × 5 meters = 182,500 readings ≈ 500MB per meter!
```

### Why does it matter?

```
Memory = number_of_readings × size_per_reading
If each reading = 100 bytes
182,500 readings × 100 bytes = 18.25 MB per meter
18.25 MB × 100 meters = 1.8 GB
```

After 1 year with 100 customers, the app crashes with OutOfMemoryError.

### How would you detect this?

```java
// Add memory monitoring
@Scheduled(fixedDelay = 60000)  // Every minute
public void monitorMemory() {
    Runtime runtime = Runtime.getRuntime();
    long usedMemory = runtime.totalMemory() - runtime.freeMemory();
    long maxMemory = runtime.maxMemory();
    
    log.info("Memory usage: {} MB / {} MB", 
        usedMemory / 1_000_000, 
        maxMemory / 1_000_000
    );
    
    if (usedMemory > maxMemory * 0.8) {
        log.error("Memory usage critical!");
        alertOpsTeam();
    }
}
```

### How to fix?

**Option 1: Add data retention policy**
```java
@Scheduled(fixedDelay = 3600000)  // Every hour
public void purgeOldReadings() {
    Instant cutoff = Instant.now().minus(Duration.ofDays(90));
    
    meterAssociatedReadings.values().forEach(readings ->
        readings.removeIf(reading -> reading.time().isBefore(cutoff))
    );
    
    log.info("Purged readings older than 90 days");
}
```

**Option 2: Implement proper database persistence**
```java
@Entity
public class MeterReading {
    @Id
    @GeneratedValue
    private Long id;
    
    private String smartMeterId;
    private Instant time;
    private BigDecimal reading;
    
    // JPA handles pagination, archival, etc.
}

@Repository
public interface MeterReadingRepository extends JpaRepository<MeterReading, Long> {
    List<MeterReading> findBySmartMeterIdOrderByTimeDesc(String smartMeterId, Pageable page);
}
```

---

## 🚨 Scenario 3: "A customer reports they can see another customer's data"

### What happened?

The hardcoded meter ID bug:

```java
public Optional<List<ElectricityReading>> getReadings(String smartMeterId) {
    return Optional.ofNullable(meterAssociatedReadings.get("smart-meter-2"));  // ❌
}
```

Customer A requests their data by ID "smart-meter-5"  
API returns data for "smart-meter-2" instead  
Customer A now has access to Customer C's private energy consumption data!

### Business impact?

- **GDPR violation** - Personal data exposed
- **Legal liability** - Potential fine up to 4% of annual revenue
- **Customer trust lost** - Security breach
- **Regulatory audit** - May lose certification
- **Shutdown risk** - GDPR enforcement could require app offline

### How to prevent?

```java
@Slf4j
public class MeterReadingService {
    
    public Optional<List<ElectricityReading>> getReadings(String smartMeterId) {
        if (smartMeterId == null || smartMeterId.isEmpty()) {
            log.warn("Received request with null/empty smartMeterId");
            return Optional.empty();
        }
        
        // Audit logging - track who accessed what
        log.info("ACCESS: User {} requested readings for meter {}",
            SecurityContextHolder.getContext().getAuthentication().getName(),
            smartMeterId
        );
        
        Optional<List<ElectricityReading>> readings = 
            Optional.ofNullable(meterAssociatedReadings.get(smartMeterId));
        
        if (readings.isEmpty()) {
            log.warn("NO_DATA: No readings found for meter: {}", smartMeterId);
        }
        
        return readings;
    }
}
```

---

## 🚨 Scenario 4: "API returns correct data but prices are wildly wrong"

### What could go wrong?

1. **Calculation bug** - The cost doubling we found
2. **Wrong exchange rate** - If supporting multiple currencies
3. **Price plan misconfiguration** - Wrong unit rates in config
4. **Data corruption** - Corrupted reading values

### Example malfunction:

```
Expected cost: £10
Actual returned: £20
Root cause: .multiply(BigDecimal.valueOf(2)) in calculateAverageReading()
```

### How to debug?

```java
@Service
@Slf4j
public class PricePlanService {
    
    public Optional<Map<String, BigDecimal>> getConsumptionCostOfElectricityReadingsForEachPricePlan(String smartMeterId) {
        Optional<List<ElectricityReading>> electricityReadings = 
            meterReadingService.getReadings(smartMeterId);

        if (!electricityReadings.isPresent()) {
            return Optional.empty();
        }

        return Optional.of(pricePlans.stream().collect(
            Collectors.toMap(PricePlan::getPlanName, pricePlan -> {
                BigDecimal cost = calculateCost(electricityReadings.get(), pricePlan);
                
                // DEBUG LOGGING - Remove in production
                log.info("Cost calculation for {}: readings={}, cost={}", 
                    pricePlan.getPlanName(),
                    electricityReadings.get().size(),
                    cost
                );
                
                return cost;
            })
        ));
    }
    
    private BigDecimal calculateCost(List<ElectricityReading> readings, PricePlan plan) {
        BigDecimal average = calculateAverageReading(readings);
        BigDecimal timeElapsed = calculateTimeElapsed(readings);
        
        log.debug("Average: {}, TimeElapsed: {}, UnitRate: {}", 
            average, timeElapsed, plan.getUnitRate());
        
        BigDecimal cost = average.divide(timeElapsed, RoundingMode.HALF_UP)
            .multiply(plan.getUnitRate());
        
        log.debug("Calculated cost: {}", cost);
        return cost;
    }
}
```

### How to test?

Add explicit test cases with known values:

```java
@Test
void costCalculationShouldBePredictable() {
    // Known scenario: 
    // 2 readings 1 hour apart
    // Average reading: 10 kW
    // Duration: 1 hour
    // Unit rate: £2 per kWh
    // Expected: 10 * 1 * 2 = £20
    
    Instant now = Instant.now();
    List<ElectricityReading> readings = List.of(
        new ElectricityReading(now, BigDecimal.TEN),
        new ElectricityReading(now.plus(Duration.ofHours(1)), BigDecimal.TEN)
    );
    
    PricePlan plan = new PricePlan("test", "Test", BigDecimal.valueOf(2), Collections.emptyList());
    BigDecimal cost = pricePlanService.calculateCostForReadings(readings, plan);
    
    assertEquals(BigDecimal.valueOf(20), cost, "Cost should be 20");
}
```

---

## 🚨 Scenario 5: "POST /readings/store crashes with 500 for one customer"

### What's happening?

```
Customer uploads 1 reading:
POST /readings/store
{
  "smartMeterId": "smart-meter-99",
  "electricityReadings": [
    {"time": 1606636800, "reading": 0.0503}
  ]
}

Response: 500 Internal Server Error
Server log: java.util.NoSuchElementException at PricePlanService.java:57
```

### Why?

```java
private BigDecimal calculateTimeElapsed(List<ElectricityReading> electricityReadings) {
    ElectricityReading first = electricityReadings.stream()
        .min(Comparator.comparing(ElectricityReading::time))
        .get();  // ❌ Only 1 reading, stream is empty!
}
```

### Impact?

- Customer cannot upload their data
- No error message about the problem
- Support team sees "500 error" but no details
- Takes hours to debug

### Fix?

```java
private BigDecimal calculateTimeElapsed(List<ElectricityReading> electricityReadings) {
    if (electricityReadings.size() < 2) {
        throw new IllegalArgumentException(
            "Cannot calculate time elapsed with less than 2 readings. " +
            "Received " + electricityReadings.size() + " reading(s)."
        );
    }
    
    ElectricityReading first = electricityReadings.stream()
        .min(Comparator.comparing(ElectricityReading::time))
        .orElseThrow(() -> new IllegalStateException("No readings found"));
    
    ElectricityReading last = electricityReadings.stream()
        .max(Comparator.comparing(ElectricityReading::time))
        .orElseThrow(() -> new IllegalStateException("No readings found"));
    
    return BigDecimal.valueOf(
        Duration.between(first.time(), last.time()).getSeconds() / 3600.0
    );
}
```

Now customer gets a clear message:

```json
{
  "error": "VALIDATION_ERROR",
  "message": "Cannot calculate time elapsed with less than 2 readings. Received 1 reading(s)."
}
```

---

## 📊 Load Testing Scenario

### "We're going live tomorrow. Will this handle 1000 customers?"

**Test setup:**
```bash
# Using Apache JMeter or wrk
wrk -t 4 -c 100 -d 30s http://localhost:8080/readings/read/smart-meter-0

# Expected:
# - 4 threads
# - 100 concurrent connections  
# - Run for 30 seconds
```

**What will fail?**

1. **Memory**: 1000 customers × 100 readings = 100K readings = 10+ MB
2. **Thread pool**: Default is 200 threads, probably exhausted
3. **Response time**: Single-threaded calculation becomes bottleneck
4. **Database**: If added, single connection pool bottleneck

### Improvements needed:

```java
// application.yml - Increase resources
server:
  tomcat:
    threads:
      max: 500
      min-spare: 20
    max-connections: 2000
    
spring:
  datasource:
    hikari:
      maximum-pool-size: 20
      minimum-idle: 5
```

---

## 🔍 Post-Deployment Monitoring

After fixing all issues and deploying, what should you monitor?

### Critical Metrics (Alert immediately):

```prometheus
# Error rate > 1%
rate(http_requests_total{status=~"5.."}[5m]) > 0.01

# P95 latency > 1 second
histogram_quantile(0.95, http_request_duration_seconds_bucket) > 1

# Memory > 80% of max
jvm_memory_usage_bytes{area="heap"} > max_heap * 0.8

# Readings not found > 10%  (indicates data loss)
rate(meter_readings_not_found[5m]) / rate(meter_readings_retrieved[5m]) > 0.1
```

### Warning Metrics (Investigate):

```prometheus
# Error rate > 0.1%
rate(http_requests_total{status=~"5.."}[5m]) > 0.001

# P99 latency > 500ms
histogram_quantile(0.99, http_request_duration_seconds_bucket) > 0.5

# Memory > 60%
jvm_memory_usage_bytes{area="heap"} > max_heap * 0.6

# Throughput dropping
rate(http_requests_total[5m]) < expected_baseline
```

---

## 🎤 How to Explain This in Interview

**Interviewer:** "Walk us through how you'd troubleshoot the 500 error issue you found."

**Your answer:**
> "First, I'd check the logs to see the exact exception. But I noticed there are NO logs in this application, so I'd add structured logging immediately using SLF4J.
>
> Looking at the code, the POST endpoint calls `storeReadings()` which calculates the time elapsed between readings. The issue is in `calculateTimeElapsed()` - it calls `.get()` on a stream without checking if it's empty. If a customer uploads only 1 reading, that stream is empty, throwing `NoSuchElementException`.
>
> The fix is to:
> 1. Validate that we have at least 2 readings before calculating time elapsed
> 2. Use `.orElseThrow()` instead of `.get()` for a better error message
> 3. Return a proper 400 BAD_REQUEST with a clear message explaining the minimum requirement
> 4. Log the error so support can see what went wrong
>
> This illustrates a broader issue: edge cases aren't considered. We need comprehensive test coverage for single readings, null values, and boundary conditions."

**Why this answer works:**
- Shows you found a real bug (verified by code inspection)
- Explains root cause clearly
- Proposes practical fix
- Mentions testing and observability
- Shows production-mindset (logging, user experience, support handover)

---

## 📋 Quick Reference: Interview Topics

### If asked about observability:
> "Observability is three pillars: Logs, Metrics, and Traces. Right now this app has NONE.
> - **Logs**: Should capture every important action, structured as JSON for parsing
> - **Metrics**: Should track request counts, latencies, business events like 'price comparison performed'
> - **Traces**: If a request takes 30 seconds, we should see which component is slow
> 
> Without this, we can only see failures AFTER customers complain."

### If asked about scalability:
> "This app uses in-memory storage which doesn't scale. We need a database for:
> - Persistence across restarts
> - Horizontal scaling (multiple app instances)
> - Query optimization (fetch only needed data)
> - Data archival (delete old readings to manage memory)
>
> Additionally, calculations are done on every request. We should cache price plans and implement pagination for large datasets."

### If asked about testing:
> "The tests only cover the happy path. We need:
> - Edge cases: 1 reading, null values, empty arrays, future dates
> - Error scenarios: meter not found, invalid input, concurrent access
> - Performance: load testing with realistic data volume
> - Integration tests: full request/response flow, not mocked
>
> Each test should assert both the response code AND the response body."

---
