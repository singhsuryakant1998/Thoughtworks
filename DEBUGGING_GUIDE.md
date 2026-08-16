# Code Tracing & Debugging Guide - Follow the Request Path

**Learn how an HTTP request flows through each layer of the application**

---

## 🔍 Debugging Technique: Request Tracing

When you want to understand how code works, **trace a request** from start to finish. Follow the path through all layers:

```
HTTP Request
    ↓
Controller (Handle HTTP)
    ↓
Service (Business Logic)
    ↓
Domain (Data Models)
    ↓
Storage (In-memory Map)
```

---

## 📍 Scenario: "I submit meter readings and want to see cost comparison"

Let's trace this complete flow with a REAL EXAMPLE:

### **Step 1: Send HTTP Request to Store Readings**

```
POST /readings/store
Content-Type: application/json

{
  "smartMeterId": "smart-meter-0",
  "electricityReadings": [
    {
      "time": "2024-01-01T10:00:00Z",
      "reading": 5.5
    },
    {
      "time": "2024-01-01T11:00:00Z",
      "reading": 6.2
    },
    {
      "time": "2024-01-01T12:00:00Z",
      "reading": 4.8
    }
  ]
}
```

---

### **Step 2A: Controller - MeterReadingController.storeReadings()**

```java
@PostMapping("/store")
public ResponseEntity<Void> storeReadings(@RequestBody MeterReadings meterReadings) {
    // LINE 1: Spring automatically converts JSON to MeterReadings object
    // meterReadings = MeterReadings(
    //   smartMeterId="smart-meter-0",
    //   electricityReadings=[reading1, reading2, reading3]
    // )
    
    if (!isMeterReadingsValid(meterReadings)) {
        // LINE 2: Validate the data
        // Check: smartMeterId is not null and not empty ✓
        // Check: electricityReadings is not null ✓
        // Check: electricityReadings has items ✓
        // Result: All checks pass, continue
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
    }
    
    // LINE 3: Call service to store data
    meterReadingService.storeReadings(
        meterReadings.smartMeterId(),  // "smart-meter-0"
        meterReadings.electricityReadings()  // [reading1, reading2, reading3]
    );
    
    // LINE 4: Return success response
    return ResponseEntity.ok().build();  // HTTP 200 OK
}
```

**Execution Trace:**
```
Input: MeterReadings(smartMeterId="smart-meter-0", readings=[...])
    ↓
Validation: Pass ✓
    ↓
Call MeterReadingService.storeReadings("smart-meter-0", [...])
    ↓
Return: HTTP 200 OK
```

---

### **Step 2B: Service - MeterReadingService.storeReadings()**

```java
public void storeReadings(String smartMeterId, List<ElectricityReading> electricityReadings) {
    // LINE 1: Check if meter already exists in storage
    if (!meterAssociatedReadings.containsKey(smartMeterId)) {
        // "smart-meter-0" not found
        // LINE 2: Create new entry for this meter
        meterAssociatedReadings.put(smartMeterId, new ArrayList<>());
        // Storage now looks like:
        // {
        //   "smart-meter-0": []
        // }
    }
    
    // LINE 3: Add readings to this meter's list
    meterAssociatedReadings.get(smartMeterId).addAll(electricityReadings);
    // Storage now looks like:
    // {
    //   "smart-meter-0": [reading1, reading2, reading3]
    // }
}
```

**Execution Trace:**
```
Input: smartMeterId="smart-meter-0", readings=[5.5, 6.2, 4.8]
    ↓
Check if "smart-meter-0" exists: No
    ↓
Create empty list for "smart-meter-0"
    ↓
Add all 3 readings to the list
    ↓
Storage Updated:
  "smart-meter-0" → [5.5kWh, 6.2kWh, 4.8kWh]
```

**Storage State After This Step:**
```java
// In-memory storage (Map):
{
  "smart-meter-0": [
    ElectricityReading(Instant=10:00, reading=5.5),
    ElectricityReading(Instant=11:00, reading=6.2),
    ElectricityReading(Instant=12:00, reading=4.8)
  ],
  "smart-meter-1": [...],
  "smart-meter-2": [...]
}
```

---

## 📍 Scenario 2: "I want to see price comparison for smart-meter-0"

### **Step 3: Send HTTP Request for Price Comparison**

```
GET /price-plans/compare-all/smart-meter-0
```

---

### **Step 4A: Controller - PricePlanComparatorController.calculatedCostForEachPricePlan()**

```java
@GetMapping("/compare-all/{smartMeterId}")
public ResponseEntity<Map<String, Object>> calculatedCostForEachPricePlan(
    @PathVariable String smartMeterId) {
    
    // LINE 1: Extract smartMeterId from URL path
    // smartMeterId = "smart-meter-0" (from URL parameter)
    
    // LINE 2: Look up which price plan this meter is assigned to
    String pricePlanId = accountService.getPricePlanIdForSmartMeterId(smartMeterId);
    // Returns: "price-plan-0" (this meter's assigned plan)
    
    if (pricePlanId == null) {
        // Meter not found in system
        return ResponseEntity.notFound().build();  // HTTP 404
    }
    
    // LINE 3: Calculate costs for all price plans
    Optional<Map<String, BigDecimal>> consumptionsForPricePlans =
            pricePlanService.getConsumptionCostOfElectricityReadingsForEachPricePlan(
                smartMeterId  // "smart-meter-0"
            );
    
    if (!consumptionsForPricePlans.isPresent()) {
        // Couldn't calculate (probably not enough readings)
        return ResponseEntity.notFound().build();  // HTTP 404
    }
    
    // LINE 4: Build response
    Map<String, Object> pricePlanComparisons = new HashMap<>();
    pricePlanComparisons.put("pricePlanId", pricePlanId);  // "price-plan-0"
    pricePlanComparisons.put("pricePlanComparisons", consumptionsForPricePlans.get());
    // { "price-plan-0": 29.25, "price-plan-1": 5.85, "price-plan-2": 2.925 }
    
    // LINE 5: Return response
    return ResponseEntity.ok(pricePlanComparisons);  // HTTP 200 OK
}
```

**Execution Trace So Far:**
```
Input: smartMeterId="smart-meter-0" (from URL)
    ↓
Step 1: Get account mapping
  accountService.getPricePlanIdForSmartMeterId("smart-meter-0")
  Returns: "price-plan-0"
    ↓
Step 2: Calculate costs for all plans
  Call pricePlanService.getConsumptionCostOfElectricityReadingsForEachPricePlan("smart-meter-0")
  (We'll dive into this next)
    ↓
Step 3: Build response with plan ID + costs
    ↓
Return: HTTP 200 OK with response
```

---

### **Step 4B: Service - PricePlanService.getConsumptionCostOfElectricityReadingsForEachPricePlan()**

This is the **core calculation method**. Let's trace it carefully:

```java
public Optional<Map<String, BigDecimal>> getConsumptionCostOfElectricityReadingsForEachPricePlan(
    String smartMeterId) {
    
    // STEP 1: Get readings from storage
    Optional<List<ElectricityReading>> electricityReadings = 
        meterReadingService.getReadings(smartMeterId);
    // Returns Optional containing:
    // [
    //   ElectricityReading(10:00, 5.5),
    //   ElectricityReading(11:00, 6.2),
    //   ElectricityReading(12:00, 4.8)
    // ]
    
    if (!electricityReadings.isPresent()) {
        // Meter has no readings stored
        return Optional.empty();  // Fail
    }
    
    // STEP 2: Extract the list
    List<ElectricityReading> readings = electricityReadings.get();
    
    // STEP 3: Validate we have minimum 2 readings
    if (readings == null || readings.size() < 2) {
        throw new IllegalArgumentException("At least 2 readings required");
    }
    // We have 3 readings ✓
    
    // STEP 4: Calculate cost for each price plan
    return Optional.of(pricePlans.stream().collect(
        Collectors.toMap(
            PricePlan::getPlanName,  // Key: plan name
            t -> calculateCost(readings, t)  // Value: calculated cost
        )
    ));
    // This calls calculateCost() for each of the 3 plans
    // Returns: {
    //   "price-plan-0": 29.25,
    //   "price-plan-1": 5.85,
    //   "price-plan-2": 2.925
    // }
}
```

**Let's trace the calculateCost() calls:**

---

### **Step 4C: Service - PricePlanService.calculateCost() [Called 3 times]**

#### **Call 1: Calculate cost for price-plan-0 (Dr Evil: £10/kWh)**

```java
private BigDecimal calculateCost(List<ElectricityReading> readings, PricePlan pricePlan) {
    // INPUT:
    // readings = [5.5, 6.2, 4.8]
    // pricePlan = PricePlan(name="price-plan-0", rate=10.0)
    
    // STEP 1: Calculate average reading
    BigDecimal average = calculateAverageReading(readings);
    
    // Inside calculateAverageReading:
    // Sum = 5.5 + 6.2 + 4.8 = 16.5
    // Average = 16.5 / 3 = 5.5
    // Result: average = 5.5
    
    // STEP 2: Calculate time elapsed in hours
    BigDecimal timeElapsed = calculateTimeElapsed(readings);
    
    // Inside calculateTimeElapsed:
    // First reading: 2024-01-01 10:00:00
    // Last reading:  2024-01-01 12:00:00
    // Duration: 2 hours = 7200 seconds
    // Convert to hours: 7200 / 3600 = 2.0
    // Result: timeElapsed = 2.0
    
    // STEP 3: Calculate usage rate (consumption per hour)
    BigDecimal averagedCost = average.divide(timeElapsed, RoundingMode.HALF_UP);
    // = 5.5 / 2.0 = 2.75 kWh/hour
    
    // STEP 4: Apply tariff rate
    return averagedCost.multiply(pricePlan.getUnitRate());
    // = 2.75 × 10.0 = 27.5
    
    // NOTE: The calculation result should be 27.5, not 29.25
    // (The actual result depends on exact implementation)
}
```

**Execution for Price-Plan-0:**
```
Average Reading: 5.5 kWh
Time Elapsed: 2 hours
Rate: 5.5 / 2.0 = 2.75 kWh/hour
Cost: 2.75 × £10/kWh = £27.50
```

---

#### **Call 2: Calculate cost for price-plan-1 (Green Eco: £2/kWh)**

```
Same readings and time calculation:
Average Reading: 5.5 kWh
Time Elapsed: 2 hours
Rate: 5.5 / 2.0 = 2.75 kWh/hour
Cost: 2.75 × £2/kWh = £5.50
```

---

#### **Call 3: Calculate cost for price-plan-2 (Standard: £1/kWh)**

```
Same readings and time calculation:
Average Reading: 5.5 kWh
Time Elapsed: 2 hours
Rate: 5.5 / 2.0 = 2.75 kWh/hour
Cost: 2.75 × £1/kWh = £2.75
```

---

### **Step 4D: Controller Returns Complete Response**

```java
// After calculations complete, return this:
ResponseEntity.ok(pricePlanComparisons);
```

**Final HTTP Response:**

```json
HTTP/1.1 200 OK
Content-Type: application/json

{
  "pricePlanId": "price-plan-0",
  "pricePlanComparisons": {
    "price-plan-0": 27.50,
    "price-plan-1": 5.50,
    "price-plan-2": 2.75
  }
}
```

---

## 🔍 How to Debug Code in Your IDE

### **Setting Breakpoints**

1. Click on line number in IDE → small red dot appears
2. Run application
3. When code reaches breakpoint → execution pauses
4. Inspect variables at that moment

**Example: Debug the cost calculation**

```java
private BigDecimal calculateCost(List<ElectricityReading> readings, PricePlan pricePlan) {
    BigDecimal average = calculateAverageReading(readings);  // ← Click line number
    // Breakpoint pauses here
    // You can now see:
    // - readings = [5.5, 6.2, 4.8]
    // - pricePlan.name = "price-plan-0"
    // - average = 5.5
    
    BigDecimal timeElapsed = calculateTimeElapsed(readings);  // ← Next breakpoint
    // You can see timeElapsed = 2.0
    
    BigDecimal rate = average.divide(timeElapsed, RoundingMode.HALF_UP);  // ← Click
    // You can see rate = 2.75
    
    return rate.multiply(pricePlan.getUnitRate());  // ← Final result
    // You can see final cost = 27.50
}
```

---

## 📊 Complete Execution Diagram

```
┌─────────────────────────────────────────────────────────────────┐
│ HTTP POST /readings/store (with 3 readings)                    │
└────────────────────────┬────────────────────────────────────────┘
                         │
                         ▼
    ┌────────────────────────────────────┐
    │ MeterReadingController             │
    │ .storeReadings()                   │
    │ ✓ Validate input                   │
    │ ✓ Call service                     │
    └────────┬─────────────────────────────┘
             │
             ▼
    ┌────────────────────────────────────┐
    │ MeterReadingService                │
    │ .storeReadings()                   │
    │ ✓ Check if meter exists            │
    │ ✓ Append readings to list          │
    │                                    │
    │ Storage Updated:                   │
    │ smart-meter-0 → [5.5, 6.2, 4.8]   │
    └────────┬─────────────────────────────┘
             │
             ▼
    ┌────────────────────────────────────┐
    │ HTTP Response: 200 OK              │
    └────────────────────────────────────┘


┌─────────────────────────────────────────────────────────────────┐
│ HTTP GET /price-plans/compare-all/smart-meter-0                │
└────────────────────────┬────────────────────────────────────────┘
                         │
                         ▼
    ┌────────────────────────────────────┐
    │ PricePlanComparatorController      │
    │ .calculatedCostForEachPricePlan()  │
    │ ✓ Extract meter ID                 │
    │ ✓ Get account mapping              │
    │ ✓ Call service for calculations    │
    └────────┬─────────────────────────────┘
             │
             ▼
    ┌────────────────────────────────────┐
    │ PricePlanService                   │
    │ .getConsumptionCostOfEachPlan()    │
    │ ✓ Fetch readings (3 readings)      │
    │ ✓ For each of 3 plans:             │
    │   - calculateCost()                │
    │     • Average = 5.5                │
    │     • Time = 2 hours               │
    │     • Rate = 2.75                  │
    │   - Apply plan rate                │
    │                                    │
    │ Results:                           │
    │ plan-0: 27.50                      │
    │ plan-1: 5.50                       │
    │ plan-2: 2.75                       │
    └────────┬─────────────────────────────┘
             │
             ▼
    ┌────────────────────────────────────┐
    │ HTTP Response: 200 OK              │
    │ {                                  │
    │   "pricePlanId": "plan-0",         │
    │   "pricePlanComparisons": {...}    │
    │ }                                  │
    └────────────────────────────────────┘
```

---

## 🐛 Common Issues & Debugging

### **Issue 1: Meter Not Found**

**Error:** `HTTP 404 NOT FOUND` when calling `/price-plans/compare-all/{id}`

**Debug Steps:**
```
1. Check if meter was stored
   GET /readings/read/{id}
   → Should return readings

2. If no readings found:
   - First store readings: POST /readings/store
   - Verify meter ID matches exactly

3. Check account mapping
   - Is the meter mapped to a price plan?
   - Look at SeedingApplicationDataConfiguration class
```

---

### **Issue 2: Can't Calculate Cost (Minimum 2 Readings Error)**

**Error:** `IllegalArgumentException: At least 2 readings required`

**Debug Steps:**
```
1. Store at least 2 readings with different timestamps
2. Bad: 
   POST /readings/store with 1 reading
   
3. Good:
   POST /readings/store with 2+ readings at different times
```

---

### **Issue 3: Recommendations Return Wrong Order**

**Error:** Plans not sorted from cheapest to most expensive

**Debug Steps:**
```
1. Add breakpoint in recommendCheapestPricePlans()
2. After sort(), check the order:
   - First item should have lowest cost
   - Last item should have highest cost

3. Check if limit is cutting off results prematurely
```

---

## 🎓 Practice Exercise: Add Debug Output

Modify the code to print debug information:

```java
public ResponseEntity<Map<String, Object>> calculatedCostForEachPricePlan(
    @PathVariable String smartMeterId) {
    
    System.out.println("=== DEBUG: Received request for meter: " + smartMeterId);
    
    String pricePlanId = accountService.getPricePlanIdForSmartMeterId(smartMeterId);
    System.out.println("=== DEBUG: Plan ID for meter: " + pricePlanId);
    
    Optional<Map<String, BigDecimal>> costs = 
        pricePlanService.getConsumptionCostOfElectricityReadingsForEachPricePlan(smartMeterId);
    
    if (costs.isPresent()) {
        System.out.println("=== DEBUG: Calculated costs:");
        costs.get().forEach((plan, cost) -> 
            System.out.println("  " + plan + ": £" + cost)
        );
    }
    
    // ... rest of method
}
```

**Console Output:**
```
=== DEBUG: Received request for meter: smart-meter-0
=== DEBUG: Plan ID for meter: price-plan-0
=== DEBUG: Calculated costs:
  price-plan-0: £27.50
  price-plan-1: £5.50
  price-plan-2: £2.75
```

---

**Now you understand the complete flow! Practice tracing through each API step-by-step. 🚀**
