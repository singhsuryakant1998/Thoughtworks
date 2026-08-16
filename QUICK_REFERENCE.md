# Interview Quick Reference - Cheat Sheet

**Review this 10 minutes before your interview!**

---

## 🚀 API Endpoints (5-Minute Reference)

### **1️⃣ Store Meter Readings**
```
POST /readings/store
Input: { "smartMeterId": "meter-0", "electricityReadings": [...] }
Output: 200 OK or 500 ERROR
Validation: Meter ID + readings must not be null/empty
```

### **2️⃣ Get Stored Readings**
```
GET /readings/read/{smartMeterId}
Output: [reading1, reading2, ...] or 404 NOT FOUND
No validation needed
```

### **3️⃣ Compare All Price Plans**
```
GET /price-plans/compare-all/{smartMeterId}
Output: { "pricePlanId": "X", "pricePlanComparisons": {...} } or 404
Validation: Meter must exist in account system + have 2+ readings
```

### **4️⃣ Get Recommendations (Cheapest First)**
```
GET /price-plans/recommend/{smartMeterId}?limit=N
Output: [{"key": "plan-1", "value": 2.50}, ...] or 400/404
Validation: limit > 0, meter must have 2+ readings
Sorting: By cost (cheapest to expensive)
```

---

## 🏗️ Code Structure

```
Controller Layer
  └─ Handles HTTP requests/responses
  └─ Validates input
  └─ Returns appropriate status codes

Service Layer
  └─ MeterReadingService: Stores/retrieves data
  └─ PricePlanService: Calculates costs
  └─ AccountService: Maps meters to plans

Domain Layer
  └─ ElectricityReading: time + reading value
  └─ MeterReadings: Request payload
  └─ PricePlan: Tariff with rate + peak multipliers
```

---

## 💰 Cost Calculation (Most Important!)

```
FORMULA: Cost = (Average Reading / Time Hours) × Rate

Example:
  Readings: 5.5 kWh (10:00), 6.2 kWh (12:00)
  Average: (5.5 + 6.2) / 2 = 5.85 kWh
  Time: 2 hours
  Rate: 5.85 / 2 = 2.925 kWh/hour
  
  If plan rate = £1/kWh → Cost = 2.925 × 1 = £2.925
  If plan rate = £10/kWh → Cost = 2.925 × 10 = £29.25

Key Requirements:
  ✓ MINIMUM 2 READINGS (need 2 timestamps)
  ✓ Different timestamps (can't calculate rate with same time)
```

---

## ✅ Testing Patterns (ARRANGE-ACT-ASSERT)

```java
@Test
public void testNameDescribingScenario() {
    // ARRANGE: Set up test data
    String meterId = "test-meter";
    MeterReadings data = new MeterReadings(meterId, readings);
    
    // ACT: Execute the API/method
    ResponseEntity<Void> response = 
        restTemplate.postForEntity("/readings/store", data, Void.class);
    
    // ASSERT: Verify expected outcome
    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
}
```

**Test Both:**
- ✅ Success cases (correct input → 200 OK)
- ❌ Error cases (bad input → 400/404/500)

---

## 🔴 Common Errors & Fixes

| Error | Cause | Fix |
|-------|-------|-----|
| 404 NOT FOUND (compare-all) | Meter not in account mapping | Store readings first + ensure meter is mapped in seeded data |
| 404 NOT FOUND (read) | No readings stored | POST to /readings/store first |
| IllegalArgumentException | Only 1 reading stored | Store minimum 2 readings with different timestamps |
| 400 BAD REQUEST | Invalid limit parameter | limit must be > 0 |
| 500 ERROR (store) | Null meter ID or readings | Validate input before sending |

---

## 📝 Java Techniques You Need

### **Streams**
```java
list.stream()
  .map(item → transform(item))        // Transform each item
  .filter(item → condition(item))     // Keep only matching items
  .reduce(initial, (a, b) → a + b)   // Combine into single value
  .collect(Collectors.toMap(k, v))   // Convert to Map
```

### **Optional (May or May not exist)**
```java
Optional<Data> result = service.getData();
if (result.isPresent()) {
    Data data = result.get();
} else {
    return ResponseEntity.notFound().build();
}
```

### **Comparators (Sorting)**
```java
list.sort(Comparator.comparing(obj → obj.getField()));
// Ascending order (smallest first)

list.sort(Comparator.comparing(obj → obj.getField()).reversed());
// Descending order (largest first)
```

### **BigDecimal (Money Calculations)**
```java
BigDecimal cost = value.multiply(rate);      // ×
BigDecimal avg = sum.divide(count);           // ÷
BigDecimal rounded = value.setScale(2, HALF_UP);  // Round
```

---

## 🎯 Spring Boot Annotations Quick Reference

| Annotation | Purpose |
|-----------|---------|
| `@RestController` | API endpoint class |
| `@PostMapping("/path")` | POST HTTP method |
| `@GetMapping("/path")` | GET HTTP method |
| `@PathVariable` | Extract from URL: `/users/{id}` |
| `@RequestParam` | Extract from query: `?limit=5` |
| `@RequestBody` | Convert JSON request to object |
| `@Service` | Business logic class (autowired) |
| `@SpringBootTest` | Integration test (full app) |
| `@Mock` | Unit test (mocked dependency) |

---

## 🧪 HTTP Status Codes (In This API)

| Code | Meaning | When Used |
|------|---------|-----------|
| 200 | OK - Success | Request processed successfully |
| 400 | Bad Request | Invalid input (e.g., limit ≤ 0) |
| 404 | Not Found | Meter not in system/no readings |
| 500 | Server Error | Input validation failed (store) |

---

## 📊 Request/Response Examples

### **Example 1: Store Readings**
```
REQUEST:
POST /readings/store
{
  "smartMeterId": "smart-meter-0",
  "electricityReadings": [
    {"time": "2024-01-01T10:00:00Z", "reading": 5.5},
    {"time": "2024-01-01T11:00:00Z", "reading": 6.2}
  ]
}

RESPONSE: 200 OK
```

### **Example 2: Get Comparison**
```
REQUEST:
GET /price-plans/compare-all/smart-meter-0

RESPONSE: 200 OK
{
  "pricePlanId": "price-plan-0",
  "pricePlanComparisons": {
    "price-plan-0": 29.25,
    "price-plan-1": 5.85,
    "price-plan-2": 2.925
  }
}
```

### **Example 3: Get Recommendations**
```
REQUEST:
GET /price-plans/recommend/smart-meter-0?limit=2

RESPONSE: 200 OK
[
  {"key": "price-plan-2", "value": 2.925},
  {"key": "price-plan-1", "value": 5.85}
]
```

---

## 🎓 Interview Questions You Might Get

### **Q1: "What happens when someone calls POST /readings/store?"**
**Answer:**
1. Spring converts JSON to `MeterReadings` object
2. Controller validates meter ID and readings are not null/empty
3. If valid, calls `MeterReadingService.storeReadings()`
4. Service stores readings in HashMap grouped by meter ID
5. Returns HTTP 200 OK

### **Q2: "How is cost calculated for a price plan?"**
**Answer:**
```
Cost = (Average Reading / Time Hours) × Unit Rate

Steps:
1. Calculate average of all readings
2. Calculate time elapsed between first and last reading (in hours)
3. Divide average by time = kWh/hour
4. Multiply by plan's unit rate (£/kWh) = final cost
```

### **Q3: "Why do you need at least 2 readings?"**
**Answer:**
```
Because cost is based on consumption RATE over TIME.
With only 1 reading, you can't calculate elapsed time.
Need: First reading time + Last reading time = Duration
```

### **Q4: "What if I submit the same meter twice?"**
**Answer:**
```
Readings APPEND (not overwrite).
- First POST: Meter has readings A + B
- Second POST: Same meter gets readings C + D
- Result: Meter now has A + B + C + D
```

### **Q5: "Write a test for the store endpoint"**
**Answer:**
```java
@Test
public void shouldStoreValidMeterReadings() {
    MeterReadings data = new MeterReadings(
        "test-meter",
        Arrays.asList(
            new ElectricityReading(Instant.now(), BigDecimal.valueOf(5.5)),
            new ElectricityReading(Instant.now().plus(Duration.ofHours(1)), BigDecimal.valueOf(6.2))
        )
    );
    
    ResponseEntity<Void> response = 
        restTemplate.postForEntity("/readings/store", data, Void.class);
    
    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
}
```

### **Q6: "What would you do if the API was too slow?"**
**Answer:**
```
1. Add database instead of HashMap (persistence + indexing)
2. Add caching for frequently accessed data
3. Optimize calculation algorithm
4. Profile code to find bottlenecks
5. Consider async processing for heavy calculations
```

### **Q7: "Design an API to get monthly cost trends"**
**Answer:**
```
GET /meters/{meterId}/costs?year=2024&month=1

1. Fetch all readings for that month
2. Group readings by week/day
3. Calculate cost for each period
4. Return chronological cost data

Example Response:
{
  "meter": "smart-meter-0",
  "year": 2024,
  "month": 1,
  "dailyCosts": [
    {"date": "2024-01-01", "cost": 15.50},
    {"date": "2024-01-02", "cost": 14.20},
    ...
  ]
}
```

---

## 💪 Interview Survival Tips

1. **Understand the Flow**
   - HTTP Request → Controller → Service → Domain → Storage
   - You need to trace requests end-to-end

2. **Know the Calculation**
   - Cost = (Average / Time) × Rate
   - You'll probably need to code this

3. **Test Everything**
   - Write tests for success cases
   - Write tests for error cases
   - Use ARRANGE-ACT-ASSERT pattern

4. **Ask Clarifying Questions**
   - "What should happen if...?"
   - "Should I validate...?"
   - "What error should I return if...?"

5. **Start Simple, Add Features**
   - Write basic API first
   - Then add validation
   - Then add tests
   - Then optimize

6. **Handle Errors Gracefully**
   - Always validate input
   - Return appropriate HTTP status
   - Provide meaningful error messages

---

## ⏱️ 1-Hour Before Interview Checklist

- [ ] Review the 4 API endpoints
- [ ] Understand cost calculation formula
- [ ] Know ARRANGE-ACT-ASSERT test pattern
- [ ] Remember Spring annotations
- [ ] Think of 2-3 practice APIs to design
- [ ] Get water, take deep breath
- [ ] You got this! 💪

---

## 📚 Reference Files in This Repo

- `API_UNDERSTANDING_GUIDE.md` - Detailed explanation of every line
- `TEST_WRITING_GUIDE.md` - How to write test cases
- `DEBUGGING_GUIDE.md` - How to trace code execution
- `ARCHITECTURE_OVERVIEW.md` - System architecture
- `CHANGELOG_FIXES.md` - Bug fixes made to codebase

---

**Good luck tomorrow! You're prepared! 🎉**
