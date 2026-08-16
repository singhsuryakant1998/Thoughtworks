# How to Write Test Cases for APIs - Interview Guide

**Learn by Example: Understanding the Existing Tests**

---

## 🎯 Testing Philosophy

Before writing an API, you should write tests that specify what it should do. This is called **Test-Driven Development (TDD)**.

**Process:**
1. Write a test that describes expected behavior
2. Run test → it fails (because API doesn't exist yet)
3. Write the API code
4. Run test → it passes
5. Refactor/improve code

---

## 🧪 Example 1: Testing the Store Readings API

### **What We're Testing**
The `/readings/store` endpoint should:
1. ✅ Accept valid meter ID + readings → HTTP 200
2. ❌ Reject null meter ID → HTTP 500
3. ❌ Reject empty meter ID → HTTP 500
4. ❌ Reject null readings list → HTTP 500
5. ❌ Reject empty readings list → HTTP 500

### **Test Case 1: Valid Storage**

```java
@Test
public void givenValidMeterReadingsShouldStore() throws Exception {
    // ARRANGE: Set up test data
    MeterReadings meterReadings = new MeterReadings(
        "test-meter-1",
        Arrays.asList(
            new ElectricityReading(Instant.now(), BigDecimal.valueOf(5.5)),
            new ElectricityReading(Instant.now(), BigDecimal.valueOf(6.2))
        )
    );
    
    // ACT: Send POST request to store endpoint
    ResponseEntity<Void> response = restTemplate.postForEntity(
        "/readings/store",
        meterReadings,
        Void.class
    );
    
    // ASSERT: Verify response is 200 OK
    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
}
```

**Breakdown:**

| Part | Explanation |
|------|-------------|
| `@Test` | JUnit marks this as a test method |
| **ARRANGE** | Set up test data (meter ID, readings) |
| **ACT** | Call the API with test data |
| **ASSERT** | Verify the response matches expectation |
| `restTemplate.postForEntity()` | Makes HTTP POST request |
| `HttpStatus.OK` | HTTP 200 response code |

---

### **Test Case 2: Null Meter ID (Should Fail)**

```java
@Test
public void givenNullMeterIdShouldReturnError() throws Exception {
    // ARRANGE: Create readings with null meter ID
    MeterReadings meterReadings = new MeterReadings(
        null,  // ← NULL METER ID
        Arrays.asList(
            new ElectricityReading(Instant.now(), BigDecimal.valueOf(5.5))
        )
    );
    
    // ACT: Send request with invalid data
    ResponseEntity<Void> response = restTemplate.postForEntity(
        "/readings/store",
        meterReadings,
        Void.class
    );
    
    // ASSERT: Should return HTTP 500 ERROR
    assertThat(response.getStatusCode()).isEqualTo(
        HttpStatus.INTERNAL_SERVER_ERROR
    );
}
```

---

### **Test Case 3: Empty Meter ID (Should Fail)**

```java
@Test
public void givenEmptyMeterIdShouldReturnError() throws Exception {
    // ARRANGE
    MeterReadings meterReadings = new MeterReadings(
        "",  // ← EMPTY STRING
        Arrays.asList(
            new ElectricityReading(Instant.now(), BigDecimal.valueOf(5.5))
        )
    );
    
    // ACT
    ResponseEntity<Void> response = restTemplate.postForEntity(
        "/readings/store",
        meterReadings,
        Void.class
    );
    
    // ASSERT
    assertThat(response.getStatusCode()).isEqualTo(
        HttpStatus.INTERNAL_SERVER_ERROR
    );
}
```

---

### **Test Case 4: Null Readings List (Should Fail)**

```java
@Test
public void givenNullReadingsListShouldReturnError() throws Exception {
    // ARRANGE
    MeterReadings meterReadings = new MeterReadings(
        "test-meter-1",
        null  // ← NULL READINGS
    );
    
    // ACT
    ResponseEntity<Void> response = restTemplate.postForEntity(
        "/readings/store",
        meterReadings,
        Void.class
    );
    
    // ASSERT
    assertThat(response.getStatusCode()).isEqualTo(
        HttpStatus.INTERNAL_SERVER_ERROR
    );
}
```

---

### **Test Case 5: Empty Readings List (Should Fail)**

```java
@Test
public void givenEmptyReadingsListShouldReturnError() throws Exception {
    // ARRANGE
    MeterReadings meterReadings = new MeterReadings(
        "test-meter-1",
        new ArrayList<>()  // ← EMPTY LIST
    );
    
    // ACT
    ResponseEntity<Void> response = restTemplate.postForEntity(
        "/readings/store",
        meterReadings,
        Void.class
    );
    
    // ASSERT
    assertThat(response.getStatusCode()).isEqualTo(
        HttpStatus.INTERNAL_SERVER_ERROR
    );
}
```

---

### **Test Case 6: Multiple Submissions Should Append (Not Overwrite)**

```java
@Test
public void givenMultipleBatchesShouldAppendReadings() throws Exception {
    String meterId = "test-meter-1";
    
    // ARRANGE: First batch of readings
    MeterReadings batch1 = new MeterReadings(
        meterId,
        Arrays.asList(
            new ElectricityReading(Instant.parse("2024-01-01T10:00:00Z"), BigDecimal.valueOf(5.5))
        )
    );
    
    // ACT: Store first batch
    restTemplate.postForEntity("/readings/store", batch1, Void.class);
    
    // ARRANGE: Second batch of readings
    MeterReadings batch2 = new MeterReadings(
        meterId,
        Arrays.asList(
            new ElectricityReading(Instant.parse("2024-01-01T11:00:00Z"), BigDecimal.valueOf(6.2))
        )
    );
    
    // ACT: Store second batch
    restTemplate.postForEntity("/readings/store", batch2, Void.class);
    
    // ASSERT: Read all readings
    ResponseEntity<List<ElectricityReading>> response = 
        restTemplate.getForEntity("/readings/read/" + meterId, List.class);
    
    // Should have 2 readings (not just the latest batch)
    assertThat(response.getBody()).hasSize(2);
}
```

**Key Learning:** Appending means both batches are stored, not one replacing the other.

---

## 🧪 Example 2: Testing the Price Comparison API

### **What We're Testing**
The `/price-plans/compare-all/{smartMeterId}` endpoint should:
1. ✅ Compare costs across all 3 price plans
2. ✅ Return current plan ID in response
3. ❌ Return 404 if meter not in system
4. ❌ Return 404 if meter has no readings

### **Test Case 1: Get Cost Comparison**

```java
@Test
public void givenMeterWithReadingsShouldReturnCostComparison() throws Exception {
    String meterId = "smart-meter-0";
    
    // ARRANGE: The seeded data includes smart-meter-0 with readings
    // (Already set up by @SpringBootTest)
    
    // ACT: Call compare-all endpoint
    ResponseEntity<Map> response = restTemplate.getForEntity(
        "/price-plans/compare-all/" + meterId,
        Map.class
    );
    
    // ASSERT: Response should be 200 OK
    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
    
    // ASSERT: Response should have pricePlanId
    Map body = response.getBody();
    assertThat(body).containsKey("pricePlanId");
    
    // ASSERT: Response should have pricePlanComparisons
    assertThat(body).containsKey("pricePlanComparisons");
    
    // ASSERT: Comparisons should have 3 entries (one per plan)
    Map comparisons = (Map) body.get("pricePlanComparisons");
    assertThat(comparisons).hasSize(3);
}
```

**Annotations:**
- `@SpringBootTest` → Starts the entire Spring application for testing
- The test uses real endpoints (integration test, not unit test)
- Seeded data is already available

---

### **Test Case 2: Unknown Meter Returns 404**

```java
@Test
public void givenUnknownMeterShouldReturn404() throws Exception {
    // ARRANGE: Use a meter ID that doesn't exist in the system
    String unknownMeterId = "meter-that-does-not-exist";
    
    // ACT
    ResponseEntity<Map> response = restTemplate.getForEntity(
        "/price-plans/compare-all/" + unknownMeterId,
        Map.class
    );
    
    // ASSERT: Should return 404 NOT FOUND
    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
}
```

---

### **Test Case 3: Verify Correct Price Plan is Set**

```java
@Test
public void shouldReturnCurrentPricePlanInComparison() throws Exception {
    String meterId = "smart-meter-0";
    
    // ACT
    ResponseEntity<Map> response = restTemplate.getForEntity(
        "/price-plans/compare-all/" + meterId,
        Map.class
    );
    
    // ASSERT: The returned pricePlanId should match what's mapped for this meter
    Map body = response.getBody();
    String returnedPlanId = (String) body.get("pricePlanId");
    
    // smart-meter-0 is mapped to price-plan-0 in seeded data
    assertThat(returnedPlanId).isEqualTo("price-plan-0");
}
```

---

## 🧪 Example 3: Testing the Recommendations API

### **What We're Testing**
The `/price-plans/recommend/{smartMeterId}?limit=N` endpoint should:
1. ✅ Return plans sorted cheapest to most expensive
2. ✅ Limit results to N plans (if provided)
3. ❌ Reject limit ≤ 0 with HTTP 400
4. ❌ Return 404 if meter not found

### **Test Case 1: Get Recommendations With Limit**

```java
@Test
public void givenLimitShouldReturnTopNCheapestPlans() throws Exception {
    String meterId = "smart-meter-0";
    
    // ACT: Request top 2 cheapest plans
    ResponseEntity<List> response = restTemplate.getForEntity(
        "/price-plans/recommend/" + meterId + "?limit=2",
        List.class
    );
    
    // ASSERT: Should be 200 OK
    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
    
    // ASSERT: Should have exactly 2 plans
    assertThat(response.getBody()).hasSize(2);
}
```

---

### **Test Case 2: Reject Invalid Limit**

```java
@Test
public void givenNegativeLimitShouldReturnBadRequest() throws Exception {
    String meterId = "smart-meter-0";
    
    // ACT: Request with limit = -5
    ResponseEntity<List> response = restTemplate.getForEntity(
        "/price-plans/recommend/" + meterId + "?limit=-5",
        List.class
    );
    
    // ASSERT: Should return 400 BAD REQUEST
    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
}
```

---

### **Test Case 3: Verify Sorting (Cheapest First)**

```java
@Test
public void recommendationsShouldBeSortedByCheapestFirst() throws Exception {
    String meterId = "smart-meter-0";
    
    // ACT
    ResponseEntity<List<Map>> response = restTemplate.getForEntity(
        "/price-plans/recommend/" + meterId,
        List.class
    );
    
    List<Map> recommendations = response.getBody();
    
    // ASSERT: Get costs from each recommendation
    BigDecimal firstCost = new BigDecimal(
        recommendations.get(0).get("value").toString()
    );
    BigDecimal secondCost = new BigDecimal(
        recommendations.get(1).get("value").toString()
    );
    BigDecimal thirdCost = new BigDecimal(
        recommendations.get(2).get("value").toString()
    );
    
    // ASSERT: Costs should be in ascending order (cheapest first)
    assertThat(firstCost).isLessThan(secondCost);
    assertThat(secondCost).isLessThan(thirdCost);
}
```

---

## 🧪 Example 4: Unit Test for Service Layer

### **Testing a Service Method (Not via HTTP)**

Instead of using `restTemplate` and going through the full HTTP stack, unit tests can directly call service methods.

```java
@RunWith(MockitoRunner.class)
public class PricePlanServiceTest {
    
    @Mock
    private MeterReadingService meterReadingService;
    
    @InjectMocks
    private PricePlanService pricePlanService;
    
    @Test
    public void givenReadingsShouldCalculateCostForEachPlan() {
        // ARRANGE: Create mock readings
        List<ElectricityReading> readings = Arrays.asList(
            new ElectricityReading(
                Instant.parse("2024-01-01T10:00:00Z"),
                BigDecimal.valueOf(5.5)
            ),
            new ElectricityReading(
                Instant.parse("2024-01-01T12:00:00Z"),
                BigDecimal.valueOf(6.2)
            )
        );
        
        // ARRANGE: Mock the service to return these readings
        when(meterReadingService.getReadings("test-meter"))
            .thenReturn(Optional.of(readings));
        
        // ACT: Call the service method directly
        Optional<Map<String, BigDecimal>> result = 
            pricePlanService.getConsumptionCostOfElectricityReadingsForEachPricePlan(
                "test-meter"
            );
        
        // ASSERT: Should have calculated costs
        assertThat(result).isPresent();
        assertThat(result.get()).hasSize(3); // 3 price plans
    }
}
```

**Key Differences:**
- **Integration Test** (with `@SpringBootTest`): Tests full HTTP flow, uses real database/services
- **Unit Test** (with `@Mock`): Tests one class in isolation, mocks dependencies

---

## 📋 Test Structure Template

Use this template for any test:

```java
@Test
public void testNameDescribingWhatShouldHappen() {
    // ===== ARRANGE =====
    // Set up test data, mocks, etc.
    String meterId = "test-meter-1";
    MeterReadings testData = new MeterReadings(meterId, readings);
    
    // ===== ACT =====
    // Execute the code being tested
    ResponseEntity<Void> response = restTemplate.postForEntity(
        "/readings/store",
        testData,
        Void.class
    );
    
    // ===== ASSERT =====
    // Verify the results match expectations
    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
}
```

---

## ✅ Common Assertions

| Assertion | Meaning |
|-----------|---------|
| `assertThat(x).isEqualTo(y)` | x equals y |
| `assertThat(x).isNotEqualTo(y)` | x does not equal y |
| `assertThat(x).isNull()` | x is null |
| `assertThat(x).isNotNull()` | x is not null |
| `assertThat(x).isTrue()` | boolean x is true |
| `assertThat(x).isFalse()` | boolean x is false |
| `assertThat(list).hasSize(3)` | list has 3 items |
| `assertThat(list).isEmpty()` | list is empty |
| `assertThat(map).containsKey("key")` | map has this key |
| `assertThat(num).isLessThan(max)` | num < max |
| `assertThat(num).isGreaterThan(min)` | num > min |

---

## 🎓 Interview Practice: Write a Complete Test

**Interview Question:**
"Write a test for an endpoint that returns the total electricity consumption for a meter"

### **Solution:**

```java
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
public class ConsumptionControllerTest {
    
    @Autowired
    private TestRestTemplate restTemplate;
    
    @Autowired
    private MeterReadingService meterReadingService;
    
    @Test
    public void shouldReturnTotalConsumption() {
        // ARRANGE: Store some readings
        String meterId = "consumption-test-meter";
        List<ElectricityReading> readings = Arrays.asList(
            new ElectricityReading(Instant.parse("2024-01-01T10:00:00Z"), BigDecimal.valueOf(5.0)),
            new ElectricityReading(Instant.parse("2024-01-01T11:00:00Z"), BigDecimal.valueOf(7.0)),
            new ElectricityReading(Instant.parse("2024-01-01T12:00:00Z"), BigDecimal.valueOf(6.0))
        );
        meterReadingService.storeReadings(meterId, readings);
        
        // ACT: Call consumption endpoint
        ResponseEntity<BigDecimal> response = restTemplate.getForEntity(
            "/meters/consumption/" + meterId,
            BigDecimal.class
        );
        
        // ASSERT: Should return 200 OK
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        
        // ASSERT: Total consumption = 5 + 7 + 6 = 18
        assertThat(response.getBody()).isEqualTo(BigDecimal.valueOf(18));
    }
    
    @Test
    public void givenUnknownMeterShouldReturn404() {
        // ACT
        ResponseEntity<BigDecimal> response = restTemplate.getForEntity(
            "/meters/consumption/unknown-meter",
            BigDecimal.class
        );
        
        // ASSERT
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }
}
```

---

## 💡 Key Takeaways for Interview

1. **Test Structure**: ARRANGE → ACT → ASSERT
2. **Naming**: Test names should describe what's being tested and expected outcome
3. **Coverage**: Test both success cases AND error cases
4. **Assertions**: Use clear assertions that make expectations obvious
5. **Independence**: Each test should be independent (don't rely on other tests)
6. **Mocking**: Use mocks to isolate the code being tested
7. **Real Data**: Use realistic test data that matches production scenarios

---

**Now you're ready to write APIs and tests for your interview! 🚀**
