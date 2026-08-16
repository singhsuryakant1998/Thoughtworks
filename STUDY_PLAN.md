# 📚 Complete Study Plan - Interview Preparation

**Recommended Reading Order for Maximum Learning**

---

## 📋 Available Study Materials

You now have **4 comprehensive guides** created specifically for your interview preparation:

| Document | Focus | Time | Best For |
|----------|-------|------|----------|
| **QUICK_REFERENCE.md** ⭐ | Quick facts | 10 min | Review right before interview |
| **API_UNDERSTANDING_GUIDE.md** 📖 | Deep understanding | 45 min | Line-by-line code explanation |
| **TEST_WRITING_GUIDE.md** ✍️ | Writing tests | 30 min | Learning test patterns |
| **DEBUGGING_GUIDE.md** 🔍 | Code tracing | 30 min | Understanding execution flow |

---

## 🎯 Recommended Study Schedule

### **Today (Before Tomorrow's Interview)**

#### **Session 1: Get Overview (30 minutes)**
1. Read `ARCHITECTURE_OVERVIEW.md` (5 min) - Understand the big picture
2. Read `QUICK_REFERENCE.md` (10 min) - Key facts and formulas
3. Skim `API_UNDERSTANDING_GUIDE.md` (15 min) - Don't read every word, just get familiar

**Goal:** Know what the project does and how APIs are structured

---

#### **Session 2: Deep Dive - Controllers (45 minutes)**
1. Read `API_UNDERSTANDING_GUIDE.md` - **Sections 1-3** (30 min)
   - Overview
   - API 1: Store Meter Readings
   - API 2: Read Meter Readings
   
2. Code along: Open `MeterReadingController.java` in your editor and follow along with the guide

**Goal:** Understand the first 2 APIs completely, line by line

---

#### **Session 3: Deep Dive - Services (45 minutes)**
1. Read `API_UNDERSTANDING_GUIDE.md` - **Sections 4-5** (30 min)
   - API 3: Compare All Price Plans
   - API 4: Recommendations
   
2. Code along: Open both controller files and trace requests

**Goal:** Understand the price comparison and recommendation APIs

---

#### **Session 4: Cost Calculation Deep Dive (30 minutes)**
1. Read `API_UNDERSTANDING_GUIDE.md` - **Section 6** (20 min)
   - Deep Dive: Cost Calculation Logic
   
2. On paper: Draw the calculation with example numbers (5.5, 6.2, 4.8)

**Goal:** Completely master the cost formula and logic

---

#### **Session 5: Testing (30 minutes)**
1. Read `TEST_WRITING_GUIDE.md` - First 3 sections (20 min)
   - Testing Philosophy
   - Example 1: Testing Store API
   - Example 2: Testing Price Comparison
   
2. Open `PricePlanComparatorControllerTest.java` and compare with the guide

**Goal:** Understand how to write test cases

---

#### **Session 6: Debugging & Tracing (30 minutes)**
1. Read `DEBUGGING_GUIDE.md` - **Sections 1-3** (20 min)
   - Debugging Technique
   - Scenario 1: Store Readings
   - Scenario 2: Price Comparison
   
2. Mental trace: Follow a request through all layers without looking at code

**Goal:** Be able to trace requests through the system mentally

---

#### **Session 7: Practice (30 minutes)**
1. Read `TEST_WRITING_GUIDE.md` - **Section: Interview Practice** (10 min)
2. Close all materials and try to write a test from scratch (20 min)
3. Compare your test with the guide's solution

**Goal:** Gain confidence in writing tests independently

---

#### **Session 8: Interview Prep (15 minutes)**
1. Read `QUICK_REFERENCE.md` - **Interview Questions** section (10 min)
2. Mentally answer each question without reading the answers (5 min)

**Goal:** Prepare for likely interview questions

---

#### **Final Review (10 minutes)**
1. Read `QUICK_REFERENCE.md` completely
2. Note 2-3 key concepts you want to emphasize
3. Get sleep! 😴

---

## 📊 Total Time Commitment

```
Session 1 (Overview):     30 minutes
Session 2 (Controllers 1): 45 minutes
Session 3 (Controllers 2): 45 minutes
Session 4 (Calculation):   30 minutes
Session 5 (Testing):       30 minutes
Session 6 (Debugging):     30 minutes
Session 7 (Practice):      30 minutes
Session 8 (Interview Prep):15 minutes
Final Review:              10 minutes
────────────────────────────────────
TOTAL:                     4.5 hours
```

**Realistic Timeline:**
- ✅ Can complete in 1 evening (2-3 hours focused study)
- ✅ Or spread across 2 evenings (2-2.5 hours each)
- ✅ Review QUICK_REFERENCE 15 min before interview

---

## 🎓 What You'll Know After This Study

### **By End of Session 2:**
- [ ] What the application does
- [ ] How to store meter readings
- [ ] How to retrieve readings
- [ ] What validation is needed

### **By End of Session 4:**
- [ ] How cost calculation works
- [ ] Why you need 2+ readings
- [ ] How to calculate average consumption
- [ ] How to apply tariff rates

### **By End of Session 6:**
- [ ] Complete request flow (HTTP → Controller → Service → Storage)
- [ ] How each layer works and why
- [ ] How to debug by adding breakpoints
- [ ] How to trace execution step-by-step

### **By End of Session 8:**
- [ ] How to write test cases
- [ ] Common interview questions and answers
- [ ] Confidence to write APIs from scratch
- [ ] Ability to debug when things go wrong

---

## 💡 Key Concepts to Memorize

These are the **absolute must-knows** for your interview:

### **1. Request Flow**
```
HTTP Request
    ↓
Controller (validates input, calls service)
    ↓
Service (business logic)
    ↓
Storage (HashMap with readings)
    ↓
Response (HTTP status + data)
```

### **2. Cost Calculation**
```
Cost = (Average Reading / Time Hours) × Rate

Example: 5.5 kWh, 2 hours, £10/kWh
→ (5.5 / 2) × 10 = £27.50
```

### **3. Test Pattern**
```
@Test
public void descriptiveName() {
    // ARRANGE
    // ACT
    // ASSERT
}
```

### **4. Spring Annotations**
```
@RestController     - API class
@GetMapping("/path") - GET endpoint
@PostMapping("/path") - POST endpoint
@PathVariable        - URL parameter
@RequestParam        - Query parameter
@RequestBody         - JSON body
```

### **5. HTTP Status Codes**
```
200 - OK (success)
400 - Bad Request (validation failed)
404 - Not Found (resource doesn't exist)
500 - Server Error (exception occurred)
```

---

## ❓ Practice Questions (Answer Without Looking!)

Try answering these without checking your notes. These are likely interview questions:

1. **"Walk me through what happens when someone POSTs readings"**
   - How would you explain this in 2 minutes?

2. **"Why is cost calculated the way it is?"**
   - Explain the formula and why each step matters

3. **"Write a test for storing readings with invalid input"**
   - Can you write it from memory?

4. **"The API returns 404 - what could be wrong?"**
   - What are 3 possible causes?

5. **"Design an API endpoint for daily cost trends"**
   - What would the response look like?
   - What validations would you add?

6. **"How would you debug if calculations are wrong?"**
   - Where would you add breakpoints?
   - What would you check?

---

## 🚀 Interview Day Checklist

**Morning of Interview:**
- [ ] Review QUICK_REFERENCE.md one more time (10 min)
- [ ] Take a shower and eat breakfast
- [ ] Wear comfortable clothes
- [ ] Have water available

**During Interview:**
- [ ] Listen carefully to the requirement
- [ ] Ask clarifying questions
- [ ] Start with simple solution
- [ ] Add validation and error handling
- [ ] Write tests as you go
- [ ] Don't rush - quality over speed

**Key Phrases to Use:**
- "Let me clarify - should I handle...?"
- "My approach would be..."
- "I would validate that..."
- "Here's how I would test this..."

---

## 📞 If You Get Stuck During Interview

### **If Asked to Write an API:**
1. Ask what it should do (input/output)
2. Ask what validations needed
3. Write simple version first
4. Add error handling
5. Write 2-3 test cases

### **If Asked about This Codebase:**
1. Explain the flow: Request → Controller → Service → Storage
2. Walk through an example (store readings → get comparison)
3. Explain the cost calculation
4. Show how you'd test it

### **If Asked to Debug Code:**
1. Add breakpoints
2. Inspect variables at each layer
3. Check input/output of each method
4. Verify assumptions (data exists, format correct)
5. Write test to reproduce issue

---

## 📱 Last Minute Tips (5 min before interview)

1. **Take 3 deep breaths** - Calm your nerves
2. **Remember:** You understand this codebase better than most!
3. **Key phrase:** "Cost = (Average / Time) × Rate"
4. **Remember:** Always validate input and return proper error codes
5. **Remember:** Tests follow ARRANGE → ACT → ASSERT pattern

---

## 🎉 You've Got This!

By studying these materials, you now know:
- ✅ Every line of this production code
- ✅ Why the code is structured this way
- ✅ How to write similar APIs
- ✅ How to write test cases
- ✅ How to debug when things break

**The recruiter will be impressed! 💪**

---

## 📚 Quick Links to All Guides

1. **[QUICK_REFERENCE.md](QUICK_REFERENCE.md)** - 10-minute review
2. **[API_UNDERSTANDING_GUIDE.md](API_UNDERSTANDING_GUIDE.md)** - Complete line-by-line explanation
3. **[TEST_WRITING_GUIDE.md](TEST_WRITING_GUIDE.md)** - How to write tests
4. **[DEBUGGING_GUIDE.md](DEBUGGING_GUIDE.md)** - Code tracing and debugging
5. **[ARCHITECTURE_OVERVIEW.md](ARCHITECTURE_OVERVIEW.md)** - System overview
6. **[IMPLEMENTATION_GUIDE.md](IMPLEMENTATION_GUIDE.md)** - Implementation details
7. **[INTERVIEW_PREP_SUMMARY.md](INTERVIEW_PREP_SUMMARY.md)** - Interview summary

---

**Good luck tomorrow! You're well-prepared! 🚀**

*Remember: It's not about memorizing code, it's about understanding the concepts.*
*Focus on WHY things are done a certain way, not just HOW.*
