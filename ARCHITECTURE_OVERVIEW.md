# Architecture Overview

This project is a small Spring Boot application that stores smart-meter readings and compares them against different energy tariffs to recommend the cheapest plan for a customer.

## High-level purpose

The application does three main things:

1. Accepts smart-meter readings from devices or clients
2. Stores those readings for each meter ID
3. Compares the usage against available price plans and recommends the cheapest one

---

## Main request flow

### 1) Meter readings are posted to the API
The entry point is:

- [src/main/java/uk/tw/energy/controller/MeterReadingController.java](src/main/java/uk/tw/energy/controller/MeterReadingController.java)

This controller handles:

- POST /readings/store
- GET /readings/read/{smartMeterId}

It validates the incoming payload and delegates storage/retrieval to the service layer.

### 2) Readings are stored in memory
The storage logic is in:

- [src/main/java/uk/tw/energy/service/MeterReadingService.java](src/main/java/uk/tw/energy/service/MeterReadingService.java)

This service keeps a map of:

- smartMeterId -> list of electricity readings

It exposes methods to:

- get readings for a meter
- store readings for a meter

---

## Price comparison flow

### 3) Price-plan comparison is handled by the controller
The business API for comparisons is in:

- [src/main/java/uk/tw/energy/controller/PricePlanComparatorController.java](src/main/java/uk/tw/energy/controller/PricePlanComparatorController.java)

This controller exposes:

- GET /price-plans/compare-all/{smartMeterId}
- GET /price-plans/recommend/{smartMeterId}

These endpoints:

- fetch the customer’s assigned plan
- calculate tariff costs for all price plans
- sort the results by cost
- return the cheapest recommendations

### 4) Cost calculation happens in the service layer
The calculation logic is in:

- [src/main/java/uk/tw/energy/service/PricePlanService.java](src/main/java/uk/tw/energy/service/PricePlanService.java)

This service:

- loads readings for a smart meter
- validates that there are enough readings to compute a duration-based cost
- calculates the average reading value
- calculates elapsed time between the first and last reading
- multiplies the result by each tariff’s unit rate

The result is a map of price-plan name to cost.

---

## Domain model

The key domain objects are:

- [src/main/java/uk/tw/energy/domain/ElectricityReading.java](src/main/java/uk/tw/energy/domain/ElectricityReading.java)
  - Represents one sample: timestamp + reading value

- [src/main/java/uk/tw/energy/domain/MeterReadings.java](src/main/java/uk/tw/energy/domain/MeterReadings.java)
  - Represents the JSON request payload for storing readings 

- [src/main/java/uk/tw/energy/domain/PricePlan.java](src/main/java/uk/tw/energy/domain/PricePlan.java)
  - Represents a tariff with a unit rate and optional peak-time multipliers

---

## Seeded data and app wiring

The application bootstraps default data in:

- [src/main/java/uk/tw/energy/SeedingApplicationDataConfiguration.java](src/main/java/uk/tw/energy/SeedingApplicationDataConfiguration.java)

This file seeds:

- the list of available price plans
- the mapping between smart meters and their assigned plan
- example meter readings for the demo users

This makes the app runnable immediately with sample data.

---

## Important business rule

The pricing logic depends on the elapsed time between the first and last reading. Because of that:

- at least two readings are required
- both readings must be meaningful in time
- otherwise the cost calculation cannot be completed correctly

This rule is enforced in the service layer to prevent bad data causing runtime errors or misleading prices.

---

## Testing structure

The project has a small test split:

- [src/test/java](src/test/java)
  - unit tests for services and controllers

- [src/functional-test/java](src/functional-test/java)
  - end-to-end API smoke tests using Spring Boot integration testing

These tests validate both individual logic and API behaviour.

---

## Recommended reading order

To understand the codebase quickly, read in this order:

1. [src/main/java/uk/tw/energy/controller/MeterReadingController.java](src/main/java/uk/tw/energy/controller/MeterReadingController.java)
2. [src/main/java/uk/tw/energy/controller/PricePlanComparatorController.java](src/main/java/uk/tw/energy/controller/PricePlanComparatorController.java)
3. [src/main/java/uk/tw/energy/service/MeterReadingService.java](src/main/java/uk/tw/energy/service/MeterReadingService.java)
4. [src/main/java/uk/tw/energy/service/PricePlanService.java](src/main/java/uk/tw/energy/service/PricePlanService.java)
5. [src/main/java/uk/tw/energy/domain](src/main/java/uk/tw/energy/domain)
6. [src/main/java/uk/tw/energy/SeedingApplicationDataConfiguration.java](src/main/java/uk/tw/energy/SeedingApplicationDataConfiguration.java)

This order follows the actual flow of data through the application.

---

## Summary

This project is a compact Spring Boot “energy tariff comparison” app. The main pattern is:

- receive smart-meter sample data
- store it by meter ID
- compare usage against different supplier rates
- recommend the cheapest plan

Once this flow is understood, the rest of the app becomes straightforward to maintain and extend.
