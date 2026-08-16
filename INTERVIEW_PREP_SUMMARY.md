# JOI Energy - Interview Prep Summary

## ✅ What We Accomplished

You're now fully prepared for the System Support Engineer technical screen. Here's what we've covered:

---

## 📚 Documentation Created

### 1. **INTERVIEW_ANALYSIS.md** (30 Issues Identified)
- 4 critical bugs (found & fixed)
- 6 high-priority bugs (edge cases)
- Bad smells and code quality issues
- Security concerns
- Observability gaps
- Testing deficiencies

**Use this for:** Understanding the full scope of problems in production systems and how to identify them systematically.

### 2. **IMPLEMENTATION_GUIDE.md** (Practical Fixes)
- 5 critical fixes with full code examples
- Health check implementation
- Metrics/monitoring setup
- Thread-safety improvements
- Error handling best practices

**Use this for:** Demonstrating practical solutions and implementation expertise during the interview.

### 3. **TROUBLESHOOTING_SCENARIOS.md** (Real-World Scenarios)
- 5 production failure scenarios
- Root cause analysis for each
- Step-by-step debugging approach
- Monitoring/alerting setup
- Interview talking points

**Use this for:** Answering scenario-based questions and showing production experience.

---

## 🐞 Bugs Fixed

| # | Bug | Severity | Impact | Status |
|---|-----|----------|--------|--------|
| 1 | Hardcoded meter ID | CRITICAL | Data isolation broken | ✅ FIXED |
| 2 | Inverted validation logic | CRITICAL | Crashes on valid input | ✅ FIXED |
| 3 | Wrong sort order | HIGH | Wrong recommendations | ✅ FIXED |
| 4 | Cost calculation × 2 | HIGH | Prices 2x too high | ✅ FIXED |

---

## 🎯 Key Interview Topics to Master

### Topic 1: Bug Identification
**Question:** "Walk us through how you found these bugs."

**Your answer:**
- Started by understanding requirements (energy cost comparison)
- Read test cases to understand expected behavior
- Compared tests vs actual code implementation
- Found 4 critical bugs blocking all major features
- Applied fixes and verified all tests pass

**Why this works:** Shows systematic approach, not just luck

---

### Topic 2: Root Cause Analysis
**Question:** "What causes the single-reading crash?"

**Your answer:**
```
The API accepts readings via POST /readings/store
Later, when calculating costs, it calls calculateTimeElapsed()
This method does:
    ElectricityReading first = readings.stream().min(...).get()
    
With only 1 reading:
- Stream has 1 element
- min() returns Optional with that element
- max() returns Optional with that element
- But this only works if there are DIFFERENT timestamps

With same timestamp:
- Duration = 0
- Division by zero!

Proper fix: Validate minimum 2 readings with different timestamps FIRST
```

---

### Topic 3: Observability Importance
**Question:** "How would you debug a production issue?"

**Your answer:**
> "Observability has three pillars:
>
> 1. **Logging**: Structured logs (JSON) that capture what happened. Example:
>    ```
>    {"timestamp": "2026-08-15T10:30:00Z", "event": "METER_READING_STORED", 
>     "meter_id": "smart-meter-0", "reading_count": 5, "user": "customer@example.com"}
>    ```
>
> 2. **Metrics**: Quantitative data about system behavior:
>    - Request count per endpoint
>    - Response latency (p50, p95, p99)
>    - Error rate
>    - Business metrics (e.g., 'price comparisons performed')
>
> 3. **Traces**: Follow a single request through the system to find bottlenecks.
>
> Without this, you can only see failures AFTER customers complain. With this, you see issues before they impact users."

---

### Topic 4: Thread Safety
**Question:** "This app uses a shared HashMap. What could go wrong?"

**Your answer:**
> "HashMap is not thread-safe. With concurrent access:
>
> - Thread 1: Reading data → `map.get(key)`
> - Thread 2: Writing data → `map.put(key, list); list.addAll(...)`
> - Thread 1: Gets partially-written list → Corrupted data
>
> Additionally, ArrayList is not thread-safe:
> - Thread 1: Iterating with `stream()`
> - Thread 2: Calling `addAll()` on same list
> - Result: ConcurrentModificationException
>
> Solution: Use `ConcurrentHashMap` + `CopyOnWriteArrayList` for thread safety."

---

### Topic 5: Memory Leaks
**Question:** "How does an app with 100 customers grow from 256MB to crash?"

**Your answer:**
> "The `MeterReadingService` appends readings to an ArrayList but never deletes them.
>
> With daily readings:
> - Day 1: 100 readings × 5 meters = 500 total
> - Day 30: 3000 readings × 5 meters = 15,000 total  
> - Day 365: 36,500 readings × 5 meters = 182,500 total ≈ 18 MB per meter!
>
> With 100 customers and 1+ years running:
> - 182,500 × 100 × 100 bytes per reading ≈ 1.8 GB
> - JVM heap of 256MB → OutOfMemoryError crash
>
> Fix: Implement data retention policy (keep only 90 days) or use database with pagination."

---

## 🚀 Quick Demo Commands

If they ask you to demonstrate:

```bash
# Build the app
./gradlew build

# Run the app
./gradlew bootRun

# Test an endpoint (in another terminal)
curl -X POST http://localhost:8080/readings/store \
  -H "Content-Type: application/json" \
  -d '{"smartMeterId":"smart-meter-0","electricityReadings":[{"time":1606636800,"reading":0.05},{"time":1606636860,"reading":0.06}]}'

# Get readings
curl http://localhost:8080/readings/read/smart-meter-0

# Compare prices
curl http://localhost:8080/price-plans/compare-all/smart-meter-0

# Recommend cheapest
curl http://localhost:8080/price-plans/recommend/smart-meter-0
```

---

## 📊 Test Results

```
BUILD SUCCESSFUL in 19s

All tests passing:
✅ Unit tests: 18/18 PASSED
✅ Functional tests: 4/4 PASSED
✅ Total: 22/22 PASSED
```

---

## 🎤 Common Interview Questions & Answers

### Q1: "Tell us about the worst bug you found."

> "The hardcoded meter ID in MeterReadingService. Regardless of which meter a customer requested, the API returned data for 'smart-meter-2'. This means:
> 
> 1. **Customer A** requests their data for 'smart-meter-5' → gets Customer C's data
> 2. **Privacy violation** → GDPR breach → Potential €20M fine
> 3. **No audit trail** → Can't tell who accessed what
> 4. **Silent failure** → No error message, looks successful to client
>
> Root cause: Hardcoded string from development/testing, deployed to production without code review.
>
> This taught me: Code review is critical, especially for data access paths, and tests must verify the exact data returned (not just 'success')."

---

### Q2: "How would you prevent bugs like this?"

> "Multi-layered approach:
>
> 1. **Code review**: Another developer must review, especially data access paths
> 2. **Testing**: Unit tests + integration tests that verify exact behavior
> 3. **Linting**: Tools that catch hardcoded strings
> 4. **Staging environment**: Deploy to prod-like environment first
> 5. **Monitoring**: Track that each customer accesses only their own data
> 6. **Automated testing in CI/CD**: Catch before merge"

---

### Q3: "What would you do first if the app crashes in production?"

> "1. **Stay calm** → Don't panic, think systematically
> 2. **Assess impact** → Is it affecting all users or specific use cases?
> 3. **Stop the bleeding** → Roll back or circuit-break bad endpoint
> 4. **Gather data**:
>    - Check error logs (ERROR, EXCEPTION levels)
>    - Check metrics (error rate, memory, CPU)
>    - Check traces (which component is slow?)
> 5. **Reproduce locally** → Can I make it happen with test data?
> 6. **Root cause** → What changed? Code? Load? Data?
> 7. **Fix + verify** → Apply fix, test thoroughly
> 8. **Deploy** → Controlled rollout, monitor metrics
> 9. **Postmortem** → What prevented us from catching this earlier?"

---

### Q4: "What's the single most important fix needed here?"

> "**Add comprehensive logging.** Here's why:
>
> Right now, if the app fails in production, we have ZERO visibility. The hardcoded meter ID bug? It would show as successful API calls returning valid JSON. Only when customers complained would we know.
>
> With structured logging:
> ```
> 2026-08-15 10:30:00 INFO meter_reading_service: FETCH request_id=xyz meter=smart-meter-0
> 2026-08-15 10:30:00 INFO meter_reading_service: FETCH result_id=abc meter=smart-meter-2  <- MISMATCH!
> ```
>
> We'd catch it immediately, not days later after customer complaints.
>
> Logging + Metrics + Tracing = Observability = Ability to run in production safely."

---

### Q5: "What's missing from this app for production?"

> "In order of criticality:
>
> **CRITICAL:**
> - Error handling (return 400 for user errors, not 500)
> - Input validation
> - Thread safety (use ConcurrentHashMap)
>
> **HIGH:**
> - Logging (SLF4J structured logs)
> - Database persistence (not in-memory)
> - Authentication/authorization
> - Health check endpoint
>
> **MEDIUM:**
> - Metrics and monitoring
> - Rate limiting
> - API versioning
> - Pagination for large datasets
>
> **NICE TO HAVE:**
> - Distributed tracing
> - Caching
> - API documentation"

---

## 📋 Interview Checklist

Before the interview, verify you can:

- [ ] Explain all 4 bugs in detail (root cause + impact)
- [ ] Demonstrate the fixes with code examples
- [ ] Discuss observability (logs, metrics, traces)
- [ ] Explain thread safety issues
- [ ] Walk through a production incident investigation
- [ ] Describe best practices for reliability engineering
- [ ] Discuss testing strategies
- [ ] Answer questions about scalability

---

## 🎯 Final Tips

### Communication Style
- **Be specific**: "Line 20 in MeterReadingService.java has a hardcoded meter ID"
- **Show impact**: "This would expose customer data, violating GDPR"
- **Propose solutions**: "Fix: Use the smartMeterId parameter instead of hardcoded string"
- **Think big picture**: "This indicates we need code review and integration tests"

### Show Your Experience
- Reference real production issues you've seen
- Talk about monitoring/alerting you've set up
- Mention postmortem processes
- Discuss team practices (code review, testing)

### Ask Good Questions
- "How is this app currently deployed? Docker? Kubernetes?"
- "Do we have monitoring/alerting set up?"
- "What's the SLA for this service?"
- "How many customers are using this?"
- "What's the biggest operational issue you've had?"

---

## 🎉 You're Ready!

You now have:
✅ Identified 30+ issues in the codebase  
✅ Fixed the 4 most critical bugs  
✅ Written comprehensive documentation  
✅ Created practical code examples  
✅ Prepared for scenario-based questions  
✅ All tests passing  

**Good luck with your interview!**

Remember: The goal is not to be perfect, but to show how you think systematically about reliability, observability, and customer impact.

---
