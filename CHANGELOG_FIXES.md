# Code Changes and Explanations

This document summarises the fixes made to the energy comparison service and explains why each change was necessary.

## 1) Null price plan IDs now return a proper not-found response

### Updated code
- [src/main/java/uk/tw/energy/controller/PricePlanComparatorController.java](src/main/java/uk/tw/energy/controller/PricePlanComparatorController.java)

### Issue
The controller previously fetched the customer’s assigned price plan using:

```java
String pricePlanId = accountService.getPricePlanIdForSmartMeterId(smartMeterId);
```

If the smart meter ID was unknown, this could return `null`. The code then continued processing and returned a response that looked valid even though the account mapping was missing.

### Fix
The controller now checks `pricePlanId == null` before building the comparison payload and returns `404 Not Found` immediately.

### Why this matters
- Prevents a misleading partial response
- Matches expected API semantics for unknown smart meters
- Makes debugging easier when an account mapping is missing

---

## 2) Invalid recommendation limits are rejected early

### Updated code
- [src/main/java/uk/tw/energy/controller/PricePlanComparatorController.java](src/main/java/uk/tw/energy/controller/PricePlanComparatorController.java)

### Issue
The recommendation endpoint accepted a `limit` value even when it was `0` or negative. That is not a valid business limit for “top recommended plans”.

### Fix
The controller now validates:

```java
if (limit != null && limit <= 0) {
    return ResponseEntity.badRequest().build();
}
```

### Why this matters
- Rejects invalid inputs early
- Prevents confusing or inconsistent recommendation results
- Keeps the API contract predictable for consumers

---

## 3) Time-based cost calculation now validates minimum data requirements

### Updated code
- [src/main/java/uk/tw/energy/service/PricePlanService.java](src/main/java/uk/tw/energy/service/PricePlanService.java)

### Issue
The original implementation assumed there were always at least two readings and directly called `.get()` on `Optional` and stream results. This broke when a smart meter had only one reading, or when timestamps were identical.

### Fix
The service now checks for invalid input before performing the calculation:

```java
if (readings == null || readings.size() < 2) {
    throw new IllegalArgumentException("At least 2 readings are required to calculate time elapsed");
}
```

It also validates the duration before dividing:

```java
long durationSeconds = Duration.between(first.time(), last.time()).getSeconds();
if (durationSeconds == 0) {
    throw new IllegalArgumentException("All readings have the same timestamp");
}
```

### Why this matters
- A single reading cannot produce a meaningful usage duration
- A zero-second interval means there is no valid elapsed time to compare against
- This avoids runtime failures and explains the cause of the bug clearly

---

## 4) Replaced unsafe stream access with explicit failure handling

### Updated code
- [src/main/java/uk/tw/energy/service/PricePlanService.java](src/main/java/uk/tw/energy/service/PricePlanService.java)

### Issue
The previous code used `.get()` on stream minima/maxima, which throws a runtime exception if no value exists. This is brittle and makes debugging harder.

### Fix
The code now uses `.orElseThrow(...)` with clear messages:

```java
.min(Comparator.comparing(ElectricityReading::time))
.orElseThrow(() -> new IllegalStateException("No readings found"));
```

and similarly for the maximum reading.

### Why this matters
- Makes failures explicit and easy to diagnose
- Converts vague runtime crashes into understandable exceptions
- Improves code safety and maintainability

---

## 5) Added regression tests to protect the behaviour

### Updated code
- [src/test/java/uk/tw/energy/controller/PricePlanComparatorControllerTest.java](src/test/java/uk/tw/energy/controller/PricePlanComparatorControllerTest.java)

### Tests added
- negative `limit` should return `400 Bad Request`
- missing price plan should return `404 Not Found`
- single-reading scenario should throw `IllegalArgumentException`

### Why this matters
These tests ensure the edge cases remain fixed and prevent future regressions when new features are added.

---

## Verification
The fix was verified with the targeted test suite:

```bash
./gradlew.bat test --tests uk.tw.energy.controller.PricePlanComparatorControllerTest --console=plain
```

### Result
- `BUILD SUCCESSFUL`
- 8 tests passed
- 0 failed

This confirms the fixes are working as intended and are covered by regression tests.
