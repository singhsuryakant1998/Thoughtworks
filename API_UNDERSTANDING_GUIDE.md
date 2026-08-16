# Complete API Understanding Guide - JOI Energy Spring Boot Application

**Interview Preparation Guide** - Understand every line of code to write your own API and test cases

---

## 📋 Overview

This is a **Smart Meter Energy Price Comparison API** that allows users to:
1. Store smart meter electricity readings
2. Calculate electricity costs for different price plans
3. Get price plan recommendations sorted by cheapest to most expensive

---

## 🏗️ Architecture Layers

```
┌─────────────────────────────────────────────────────┐
│  HTTP Requests                                      │
└────────────────┬────────────────────────────────────┘
                 │
┌────────────────▼────────────────────────────────────┐
│  Controllers (Handle HTTP)                          │
│  - MeterReadingController                           │
│  - PricePlanComparatorController                    │
└────────────────┬────────────────────────────────────┘
                 │
┌────────────────▼────────────────────────────────────┐
│  Services (Business Logic)                          │
│  - MeterReadingService (Storage)                    │
│  - PricePlanService (Calculation)                   │
│  - AccountService (Mapping)                         │
└────────────────┬────────────────────────────────────┘
                 │
┌────────────────▼────────────────────────────────────┐
│  Domain Models (Data)                               │
│  - ElectricityReading (Single sample)               │
│  - MeterReadings (Request payload)                  │
│  - PricePlan (Tariff)                               │
└─────────────────────────────────────────────────────┘
```

---

## 🔌 API 1: Store Meter Readings

### **Endpoint Details**
```
HTTP METHOD:  POST
URL PATH:     /readings/store
REQUEST:      JSON body with meter readings
RESPONSE:     HTTP 200 OK or 500 ERROR
```

### **Line-by-Line Code Breakdown**

```java
@PostMapping("/store")
public ResponseEntity<Void> storeReadings(@RequestBody MeterReadings meterReadings) {
```

**Explanation:**
- `@PostMapping("/store")` → This endpoint responds to POST requests at `/readings/store`
- `public ResponseEntity<Void>` → Returns HTTP response (no body content, just status code)
- `@RequestBody MeterReadings meterReadings` → Automatically deserializes JSON request into `MeterReadings` object

**Example Request:**
```json
POST /readings/store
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
    }
  ]
}
```

---

### **Validation Block**

```java
if (!isMeterReadingsValid(meterReadings)) {
    return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
}
```

**Line-by-line:**
- `if (!isMeterReadingsValid(meterReadings))` → Call validation helper function
- If validation FAILS, return HTTP 500 ERROR
- `ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)` → Creates HTTP 500 response
- `.build()` → Builds the response object

---

### **Validation Helper Method**

```java
private boolean isMeterReadingsValid(MeterReadings meterReadings) {
```

**Breakdown of validation checks:**

```java
if (meterReadings == null) {
    return false;
}
```
- Check if the entire request body is null
- If yes, validation fails → returns false

```java
String smartMeterId = meterReadings.smartMeterId();
List<ElectricityReading> electricityReadings = meterReadings.electricityReadings();
```
- Extract meter ID and readings list from request
- These will be validated next

```java
return smartMeterId != null && !smartMeterId.isEmpty()
        && electricityReadings != null && !electricityReadings.isEmpty();
```

**This returns TRUE only if ALL conditions are met:**
1. `smartMeterId != null` → Meter ID exists (not null)
2. `!smartMeterId.isEmpty()` → Meter ID is not empty string ""
3. `electricityReadings != null` → Readings list exists
4. `!electricityReadings.isEmpty()` → Readings list has at least 1 item

**Example Validation Scenarios:**

| Scenario | smartMeterId | readings | Result |
|----------|-------------|----------|--------|
| ✅ Valid | "smart-meter-0" | [reading1, reading2] | PASS |
| ❌ Null meter | null | [reading1] | FAIL |
| ❌ Empty meter | "" | [reading1] | FAIL |
| ❌ Null readings | "smart-meter-0" | null | FAIL |
| ❌ Empty readings | "smart-meter-0" | [] | FAIL |

---

### **Storage Operation**

```java
meterReadingService.storeReadings(
    meterReadings.smartMeterId(), 
    meterReadings.electricityReadings()
);
return ResponseEntity.ok().build();
```

**Line-by-line:**
- `meterReadingService.storeReadings(...)` → Call service to save data
- Pass meter ID and readings list
- `ResponseEntity.ok().build()` → Return HTTP 200 OK response

**What happens inside storeReadings() service?**
```java
public void storeReadings(String smartMeterId, List<ElectricityReading> electricityReadings) {
    // If meter doesn't exist yet, create empty list
    if (!meterAssociatedReadings.containsKey(smartMeterId)) {
        meterAssociatedReadings.put(smartMeterId, new ArrayList<>());
    }
    // Add new readings to meter's list
    meterAssociatedReadings.get(smartMeterId).addAll(electricityReadings);
}
```

**Data Structure:**
```
meterAssociatedReadings = {
  "smart-meter-0": [reading1, reading2, reading3],
  "smart-meter-1": [reading4, reading5],
  "smart-meter-2": []
}
```

---

## 🔌 API 2: Read Meter Readings

### **Endpoint Details**
```
HTTP METHOD:  GET
URL PATH:     /readings/read/{smartMeterId}
RESPONSE:     JSON array of readings OR 404 NOT FOUND
```

### **Code Breakdown**

```java
@GetMapping("/read/{smartMeterId}")
public ResponseEntity<List<ElectricityReading>> readReadings(@PathVariable String smartMeterId) {
```

**Explanation:**
- `@GetMapping("/read/{smartMeterId}")` → GET request to `/readings/read/METER_ID`
- `@PathVariable String smartMeterId` → Extract METER_ID from URL path
  - URL `/readings/read/smart-meter-0` → smartMeterId = "smart-meter-0"

---

### **Fetch and Return Logic**

```java
Optional<List<ElectricityReading>> readings = meterReadingService.getReadings(smartMeterId);
return readings.isPresent()
        ? ResponseEntity.ok(readings.get())
        : ResponseEntity.notFound().build();
```

**Line-by-line:**

1. `Optional<List<ElectricityReading>> readings = ...getReadings(smartMeterId)`
   - Get readings from service (returns Optional - may or may not exist)

2. `readings.isPresent() ? ... : ...`
   - Java ternary operator (if-else one-liner)
   - Check if readings exist

3. **If YES (isPresent = true):**
   - `ResponseEntity.ok(readings.get())` 
   - Return HTTP 200 with the readings list

4. **If NO (isPresent = false):**
   - `ResponseEntity.notFound().build()`
   - Return HTTP 404 NOT FOUND

**Example Response:**

```
GET /readings/read/smart-meter-0
Response: 200 OK

[
  {
    "time": "2024-01-01T10:00:00Z",
    "reading": 5.5
  },
  {
    "time": "2024-01-01T11:00:00Z",
    "reading": 6.2
  }
]
```

---

## 💰 API 3: Compare All Price Plans

### **Endpoint Details**
```
HTTP METHOD:  GET
URL PATH:     /price-plans/compare-all/{smartMeterId}
RESPONSE:     Cost comparison across all tariffs OR 404 NOT FOUND
```

### **Code Breakdown**

```java
@GetMapping("/compare-all/{smartMeterId}")
public ResponseEntity<Map<String, Object>> calculatedCostForEachPricePlan(
    @PathVariable String smartMeterId) {
```

**Structure:**
- Returns a Map (dictionary/JSON object) with multiple pieces of info
- Keys are strings, values can be different types (pricePlanId is String, comparisons is another Map)

---

### **Check if Meter Exists in System**

```java
String pricePlanId = accountService.getPricePlanIdForSmartMeterId(smartMeterId);
if (pricePlanId == null) {
    return ResponseEntity.notFound().build();
}
```

**Explanation:**
- Look up what price plan this meter is assigned to
- **Why?** Each meter must belong to an account with an assigned plan
- If meter not found in system → return HTTP 404

**Example Account Mapping:**
```
Smart Meter to Price Plan Mapping:
- "smart-meter-0" → "price-plan-0" (Dr Evil's tariff)
- "smart-meter-1" → "price-plan-1" (Green Eco tariff)
- "smart-meter-2" → "price-plan-2" (Standard tariff)
```

---

### **Calculate Costs for All Price Plans**

```java
Optional<Map<String, BigDecimal>> consumptionsForPricePlans =
        pricePlanService.getConsumptionCostOfElectricityReadingsForEachPricePlan(smartMeterId);

if (!consumptionsForPricePlans.isPresent()) {
    return ResponseEntity.notFound().build();
}
```

**Line-by-line:**
1. Call service to calculate cost for each tariff
2. Service returns Optional (may fail if not enough readings)
3. If calculation failed → return HTTP 404

**What happens inside this service call?**

```
For each price plan (price-plan-0, price-plan-1, price-plan-2):
  1. Get all readings for smart-meter-0
  2. Calculate average power consumption
  3. Calculate time elapsed between first and last reading
  4. Cost = (average consumption / time elapsed) × tariff rate
  
Example:
- Readings: 5.5 kWh at 10:00, 6.2 kWh at 12:00
- Average: (5.5 + 6.2) / 2 = 5.85 kWh
- Duration: 2 hours
- Price-plan-0 (£10/kWh): 5.85 / 2 × 10 = £29.25
- Price-plan-1 (£2/kWh): 5.85 / 2 × 2 = £5.85
- Price-plan-2 (£1/kWh): 5.85 / 2 × 1 = £2.925
```

---

### **Build and Return Response**

```java
Map<String, Object> pricePlanComparisons = new HashMap<>();
pricePlanComparisons.put(PRICE_PLAN_ID_KEY, pricePlanId);
pricePlanComparisons.put(PRICE_PLAN_COMPARISONS_KEY, consumptionsForPricePlans.get());
return ResponseEntity.ok(pricePlanComparisons);
```

**Line-by-line:**
1. Create new HashMap to hold response data
2. Add meter's current plan ID to response
3. Add cost calculations for all plans
4. Return HTTP 200 with complete response

**Example Response:**
```json
{
  "pricePlanId": "price-plan-0",
  "pricePlanComparisons": {
    "price-plan-0": 29.25,
    "price-plan-1": 5.85,
    "price-plan-2": 2.925
  }
}
```

---

## 🎯 API 4: Get Cheapest Price Plan Recommendations

### **Endpoint Details**
```
HTTP METHOD:  GET
URL PATH:     /price-plans/recommend/{smartMeterId}?limit=2
RESPONSE:     Sorted list of price plans (cheapest first)
PARAMETERS:   limit (optional) - how many recommendations to return
```

### **Code Breakdown**

```java
@GetMapping("/recommend/{smartMeterId}")
public ResponseEntity<List<Map.Entry<String, BigDecimal>>> recommendCheapestPricePlans(
    @PathVariable String smartMeterId,
    @RequestParam(value = "limit", required = false) Integer limit) {
```

**Line-by-line:**
- `@PathVariable String smartMeterId` → Meter ID from URL path
- `@RequestParam(value = "limit", required = false)` → Optional query parameter
  - URL: `/recommend/smart-meter-0?limit=2` → limit = 2
  - URL: `/recommend/smart-meter-0` → limit = null
  - `required = false` means it's optional

---

### **Validate Limit Parameter**

```java
if (limit != null && limit <= 0) {
    return ResponseEntity.badRequest().build();
}
```

**Explanation:**
- If limit is provided AND it's zero or negative → return HTTP 400 BAD REQUEST
- Why? Can't recommend zero or negative number of plans
- If limit is null (not provided) → that's OK, we'll return all plans

**Valid Examples:**
| URL | Limit | Valid? |
|-----|-------|--------|
| `/recommend/meter-0` | null | ✅ YES |
| `/recommend/meter-0?limit=1` | 1 | ✅ YES |
| `/recommend/meter-0?limit=3` | 3 | ✅ YES |
| `/recommend/meter-0?limit=0` | 0 | ❌ NO (400 ERROR) |
| `/recommend/meter-0?limit=-5` | -5 | ❌ NO (400 ERROR) |

---

### **Get Cost Calculations**

```java
Optional<Map<String, BigDecimal>> consumptionsForPricePlans =
        pricePlanService.getConsumptionCostOfElectricityReadingsForEachPricePlan(smartMeterId);

if (!consumptionsForPricePlans.isPresent()) {
    return ResponseEntity.notFound().build();
}
```

**Same as API 3** - calculate costs for all plans, return 404 if fails

---

### **Sort by Price and Apply Limit**

```java
List<Map.Entry<String, BigDecimal>> recommendations = 
    new ArrayList<>(consumptionsForPricePlans.get().entrySet());
recommendations.sort(Comparator.comparing(Map.Entry<String, BigDecimal>::getValue));
```

**Line-by-line:**

1. `consumptionsForPricePlans.get().entrySet()`
   - Extract all plan names and costs as entries
   - Example: [("price-plan-0", 29.25), ("price-plan-1", 5.85), ("price-plan-2", 2.925)]

2. `new ArrayList<>(...)` 
   - Convert to mutable list (so we can sort it)

3. `recommendations.sort(Comparator.comparing(...))`
   - Sort by the VALUE (cost amount) from lowest to highest
   
   **Before sort:** [("price-plan-0", 29.25), ("price-plan-1", 5.85), ("price-plan-2", 2.925)]
   **After sort:** [("price-plan-2", 2.925), ("price-plan-1", 5.85), ("price-plan-0", 29.25)]

---

### **Apply Limit**

```java
if (limit != null && limit < recommendations.size()) {
    recommendations = recommendations.subList(0, limit);
}
```

**Line-by-line:**
- If limit is provided AND it's smaller than available plans:
  - Keep only first `limit` items
  - `subList(0, limit)` → take items from index 0 to limit-1

**Example:**
- Original: [("price-plan-2", 2.925), ("price-plan-1", 5.85), ("price-plan-0", 29.25)]
- If limit=2: Keep items 0-1 → [("price-plan-2", 2.925), ("price-plan-1", 5.85)]
- If limit=5: Keep all (5 > 3) → all 3 items

---

### **Return Response**

```java
return ResponseEntity.ok(recommendations);
```

**Example Response (limit=2):**
```json
[
  {
    "key": "price-plan-2",
    "value": 2.925
  },
  {
    "key": "price-plan-1",
    "value": 5.85
  }
]
```

---

## 🧮 Deep Dive: Cost Calculation Logic

This is the **core business logic** you need to understand:

### **Formula**
```
Cost = (Average Reading / Time Elapsed) × Unit Rate
```

### **Step 1: Calculate Average Reading**

```java
private BigDecimal calculateAverageReading(List<ElectricityReading> electricityReadings) {
    BigDecimal summedReadings = electricityReadings.stream()
            .map(ElectricityReading::reading)
            .reduce(BigDecimal.ZERO, (reading, accumulator) -> reading.add(accumulator));

    return summedReadings.divide(BigDecimal.valueOf(electricityReadings.size()), RoundingMode.HALF_UP);
}
```

**Line-by-line (Java Streams):**

1. `.stream()` → Convert list to stream for processing
2. `.map(ElectricityReading::reading)` → Extract just the reading value from each item
3. `.reduce(BigDecimal.ZERO, ...)` → Sum all readings
   - Start with ZERO
   - For each reading, add it to accumulator
4. `.divide(...)` → Divide sum by count to get average
5. `RoundingMode.HALF_UP` → Standard rounding (0.5 rounds up)

**Example:**
```
Readings: [5.5, 6.2, 4.8]
Sum: 5.5 + 6.2 + 4.8 = 16.5
Count: 3
Average: 16.5 / 3 = 5.5 kWh
```

---

### **Step 2: Calculate Time Elapsed (Hours)**

```java
private BigDecimal calculateTimeElapsed(List<ElectricityReading> electricityReadings) {
    if (electricityReadings == null || electricityReadings.size() < 2) {
        throw new IllegalArgumentException("At least 2 readings are required...");
    }

    ElectricityReading first = electricityReadings.stream()
            .min(Comparator.comparing(ElectricityReading::time))
            .orElseThrow(() -> new IllegalStateException("No readings found"));

    ElectricityReading last = electricityReadings.stream()
            .max(Comparator.comparing(ElectricityReading::time))
            .orElseThrow(() -> new IllegalStateException("No readings found"));

    long durationSeconds = Duration.between(first.time(), last.time()).getSeconds();
    if (durationSeconds == 0) {
        throw new IllegalArgumentException("All readings have the same timestamp");
    }

    return BigDecimal.valueOf(durationSeconds / 3600.0);
}
```

**Line-by-line:**

1. **Validation:** Must have at least 2 readings (need 2 timestamps)
2. **Find earliest reading:** `.min(Comparator.comparing(ElectricityReading::time))`
3. **Find latest reading:** `.max(Comparator.comparing(ElectricityReading::time))`
4. **Calculate duration:** `Duration.between(first, last).getSeconds()`
5. **Check for same timestamp:** If duration=0, throw error (can't calculate rate)
6. **Convert to hours:** `durationSeconds / 3600.0` (3600 seconds = 1 hour)

**Example:**
```
Reading 1: 2024-01-01 10:00:00, value=5.5
Reading 2: 2024-01-01 12:00:00, value=6.2

Duration: 12:00 - 10:00 = 2 hours
In seconds: 2 × 3600 = 7200 seconds
Return: 7200 / 3600.0 = 2.0 hours
```

---

### **Step 3: Calculate Final Cost**

```java
private BigDecimal calculateCost(List<ElectricityReading> electricityReadings, PricePlan pricePlan) {
    BigDecimal average = calculateAverageReading(electricityReadings);
    BigDecimal timeElapsed = calculateTimeElapsed(electricityReadings);

    BigDecimal averagedCost = average.divide(timeElapsed, RoundingMode.HALF_UP);
    return averagedCost.multiply(pricePlan.getUnitRate());
}
```

**Line-by-line:**

1. Get average reading (e.g., 5.85 kWh)
2. Get time elapsed (e.g., 2 hours)
3. `average.divide(timeElapsed)` → Rate per hour = 5.85 / 2 = 2.925 kWh/hour
4. `multiply(pricePlan.getUnitRate())` → Cost = 2.925 × unit_rate

**Example with Different Price Plans:**
```
Average: 5.85 kWh
Time: 2 hours
Rate: 5.85 / 2 = 2.925 kWh/hour

Price Plan 1 (Dr Evil): £10/kWh
  Cost = 2.925 × 10 = £29.25

Price Plan 2 (Green Eco): £2/kWh
  Cost = 2.925 × 2 = £5.85

Price Plan 3 (Standard): £1/kWh
  Cost = 2.925 × 1 = £2.925
```

---

## 📊 Domain Models (Data Classes)

### **ElectricityReading**
```java
record ElectricityReading(Instant time, BigDecimal reading) {}
```
**What is it?** A single smart meter sample
- `time`: When the reading was taken (e.g., 2024-01-01T10:00:00Z)
- `reading`: Power value in kWh (e.g., 5.5)

**JSON Format:**
```json
{
  "time": "2024-01-01T10:00:00Z",
  "reading": 5.5
}
```

---

### **MeterReadings**
```java
record MeterReadings(String smartMeterId, List<ElectricityReading> electricityReadings) {}
```
**What is it?** HTTP request payload for storing readings
- `smartMeterId`: Meter identifier (e.g., "smart-meter-0")
- `electricityReadings`: List of samples

**JSON Format:**
```json
{
  "smartMeterId": "smart-meter-0",
  "electricityReadings": [
    {"time": "2024-01-01T10:00:00Z", "reading": 5.5},
    {"time": "2024-01-01T11:00:00Z", "reading": 6.2}
  ]
}
```

---

### **PricePlan**
```java
public class PricePlan {
    private String planName;           // e.g., "price-plan-0"
    private String energySupplier;     // e.g., "Dr Evil"
    private BigDecimal unitRate;       // e.g., 10.0 (£/kWh)
    private List<PeakTimeMultiplier> peakTimeMultipliers;
}
```

**What is it?** A tariff structure
- `planName`: Internal identifier
- `energySupplier`: Company name
- `unitRate`: Base price per kWh
- `peakTimeMultipliers`: Higher rates during peak times (e.g., 10× rate on Wednesday)

---

## 🧪 Interview Preparation: Write Your Own API

**Example Task:** "Write an API endpoint that calculates savings by switching from one plan to another"

### **Step 1: Define the Endpoint**
```java
@GetMapping("/savings/{smartMeterId}")
public ResponseEntity<Map<String, Object>> calculateSavings(
    @PathVariable String smartMeterId,
    @RequestParam String fromPlanId,
    @RequestParam String toPlanId) {
```

### **Step 2: Add Validation**
```java
if (fromPlanId == null || toPlanId == null) {
    return ResponseEntity.badRequest().build();
}

if (fromPlanId.equals(toPlanId)) {
    return ResponseEntity.badRequest().build(); // Same plan = no savings
}
```

### **Step 3: Calculate Costs**
```java
Optional<Map<String, BigDecimal>> costs = 
    pricePlanService.getConsumptionCostOfElectricityReadingsForEachPricePlan(smartMeterId);

if (!costs.isPresent()) {
    return ResponseEntity.notFound().build();
}
```

### **Step 4: Calculate Savings**
```java
BigDecimal currentCost = costs.get().get(fromPlanId);
BigDecimal newCost = costs.get().get(toPlanId);
BigDecimal savings = currentCost.subtract(newCost);

Map<String, Object> response = new HashMap<>();
response.put("currentPlan", fromPlanId);
response.put("newPlan", toPlanId);
response.put("currentCost", currentCost);
response.put("newCost", newCost);
response.put("savings", savings);

return ResponseEntity.ok(response);
```

---

## ✅ Summary Table

| API | Method | Path | Validation | Returns |
|-----|--------|------|-----------|---------|
| **Store** | POST | `/readings/store` | Meter ID + readings exist | 200 or 500 |
| **Read** | GET | `/readings/read/{id}` | None | 200 + data or 404 |
| **Compare** | GET | `/price-plans/compare-all/{id}` | Meter in system | 200 + costs or 404 |
| **Recommend** | GET | `/price-plans/recommend/{id}?limit=N` | limit > 0 | 200 + sorted or 400/404 |

---

## 🎓 Key Concepts for Interview

1. **REST API Principles:**
   - GET for reading data
   - POST for creating/storing data
   - Proper HTTP status codes (200, 400, 404, 500)

2. **Spring Boot Annotations:**
   - `@RestController` - API endpoint class
   - `@PostMapping/@GetMapping` - HTTP methods
   - `@PathVariable` - URL path parameters
   - `@RequestParam` - Query string parameters
   - `@RequestBody` - JSON request body

3. **Error Handling:**
   - Validate input early
   - Return appropriate HTTP status
   - Check for null/empty values

4. **Business Logic:**
   - Service layer handles calculations
   - Controller handles HTTP concerns
   - Domain models represent data

5. **Java Techniques:**
   - Streams for processing collections (`.map()`, `.reduce()`)
   - Optional for nullable values
   - Comparators for sorting
   - BigDecimal for precise money calculations

---

**Good luck with your interview tomorrow! 🎉**
