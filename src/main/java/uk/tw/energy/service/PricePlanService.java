package uk.tw.energy.service;

import org.springframework.stereotype.Service;
import uk.tw.energy.domain.ElectricityReading;
import uk.tw.energy.domain.PricePlan;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * PricePlanService handles all price calculation and comparison logic.
 * 
 * Core Responsibility:
 * - Calculate the cost of electricity consumption for each available price plan
 * - Compare costs across different tariffs to recommend the cheapest option
 * 
 * Key Business Rule:
 * Cost = (Average Power Consumption / Time Elapsed in Hours) × Unit Rate (£/kWh)
 * 
 * Why this formula?
 * - Average: Smooths out variations in readings to get typical consumption
 * - Time: Electricity rates are per kilowatt-hour, so we need to know duration
 * - Rate: Each price plan has a different unit rate (how much they charge per kWh)
 * 
 * Example:
 * Readings: 5.5 kWh at 10:00, 6.2 kWh at 12:00
 * Average: (5.5 + 6.2) / 2 = 5.85 kWh
 * Duration: 2 hours
 * Rate: £10/kWh
 * Cost: (5.85 / 2) × 10 = £29.25
 */
@Service
public class PricePlanService {

    // List of all available price plans (e.g., price-plan-0, price-plan-1, price-plan-2)
    private final List<PricePlan> pricePlans;
    
    // Service to fetch stored electricity readings for a meter
    private final MeterReadingService meterReadingService;

    public PricePlanService(List<PricePlan> pricePlans, MeterReadingService meterReadingService) {
        this.pricePlans = pricePlans;
        this.meterReadingService = meterReadingService;
    }

    /**
     * Calculates the cost of electricity consumption for EACH available price plan.
     * 
     * This is the main entry point for price comparison. It:
     * 1. Fetches all readings for the meter
     * 2. Validates that we have enough data (minimum 2 readings)
     * 3. Calculates cost for every price plan
     * 4. Returns a map: plan name → calculated cost
     * 
     * @param smartMeterId The meter ID to calculate costs for
     * @return Optional containing a map of plan name → cost
     *         Empty if meter has no readings or insufficient data
     * @throws IllegalArgumentException if less than 2 readings found
     * 
     * Example Return Value:
     * {
     *   "price-plan-0": £29.25,
     *   "price-plan-1": £5.85,
     *   "price-plan-2": £2.925
     * }
     */
    public Optional<Map<String, BigDecimal>> getConsumptionCostOfElectricityReadingsForEachPricePlan(String smartMeterId) {
        // STEP 1: Fetch all stored readings for this meter
        // A meter must have stored readings before any tariff comparison can be computed.
        Optional<List<ElectricityReading>> electricityReadings = meterReadingService.getReadings(smartMeterId);

        // STEP 2: If no readings found, we can't calculate anything
        if (!electricityReadings.isPresent()) {
            return Optional.empty();  // Return empty → API will return 404 NOT FOUND
        }

        // STEP 3: Validate we have minimum readings
        // A duration-based calculation needs at least two timestamps to compare elapsed time.
        // WHY 2? Because we need:
        // - First reading time: when measurement started
        // - Last reading time: when measurement ended
        // - Duration = Last time - First time (in hours)
        List<ElectricityReading> readings = electricityReadings.get();
        if (readings == null || readings.size() < 2) {
            throw new IllegalArgumentException("At least 2 readings are required to calculate time elapsed");
        }

        // STEP 4: Calculate cost for EVERY price plan
        // For each plan in the list, call calculateCost() and collect results into a Map
        // pricePlans.stream() → iterate through all 3 price plans
        // .collect(Collectors.toMap(...)) → convert to Map<PlanName, Cost>
        return Optional.of(pricePlans.stream().collect(
                Collectors.toMap(PricePlan::getPlanName, t -> calculateCost(readings, t))));
    }

    /**
     * Calculates electricity cost for ONE price plan using this formula:
     * 
     * COST = (Average Reading / Time Elapsed in Hours) × Unit Rate
     * 
     * Breaking it down:
     * - Average Reading: Sum of all readings / number of readings (kWh)
     * - Time Elapsed: Difference between last and first reading (hours)
     * - Unit Rate: How much this price plan charges per kWh
     * 
     * Why this formula?
     * Energy companies charge by kWh (kilowatt-hours).
     * Cost depends on:
     * 1. HOW MUCH you consumed (average reading)
     * 2. HOW LONG you used it (time elapsed)
     * 3. WHICH PLAN you're on (unit rate)
     * 
     * Real Example:
     * Readings: 5.5, 6.2, 4.8 kWh
     * Time: 10:00 to 12:00 = 2 hours
     * Plan: Price-Plan-0 @ £10/kWh
     * 
     * Step 1: Average = (5.5 + 6.2 + 4.8) / 3 = 5.5 kWh
     * Step 2: Rate per hour = 5.5 kWh / 2 hours = 2.75 kWh/hour
     * Step 3: Cost = 2.75 × £10 = £27.50
     * 
     * @param electricityReadings All readings for this meter
     * @param pricePlan The tariff to calculate cost for
     * @return Total cost as BigDecimal (for precision with money)
     */
    private BigDecimal calculateCost(List<ElectricityReading> electricityReadings, PricePlan pricePlan) {
        // LINE 1: Calculate average power consumption across ALL readings
        // The cost is based on average reading over elapsed time, then scaled by that tariff's unit rate.
        BigDecimal average = calculateAverageReading(electricityReadings);

        // LINE 2: Calculate time elapsed between FIRST and LAST reading (in hours)
        // WHY FIRST and LAST? They define the measurement period
        BigDecimal timeElapsed = calculateTimeElapsed(electricityReadings);

        // LINE 3: Calculate consumption rate (kWh per hour)
        // Formula: average reading / time = kWh/hour
        // Example: 5.5 kWh / 2 hours = 2.75 kWh/hour
        BigDecimal averagedCost = average.divide(timeElapsed, RoundingMode.HALF_UP);

        // LINE 4: Apply the tariff rate to get final cost
        // Formula: (kWh/hour) × (£/kWh) = £
        // Example: 2.75 × £10 = £27.50
        // Note: RoundingMode.HALF_UP means 0.5 rounds up (standard rounding)
        return averagedCost.multiply(pricePlan.getUnitRate());
    }

    /**
     * Calculates the AVERAGE power consumption across all readings.
     * 
     * Why average? Power consumption varies throughout the day.
     * Average smooths out peaks and valleys to get a representative value.
     * 
     * Method Uses Java Streams (Functional Programming):
     * .stream() → Convert list to stream for processing
     * .map(ElectricityReading::reading) → Extract just the reading value (kWh) from each item
     * .reduce(zero, accumulator) → Sum all values together
     * .divide() → Divide by count to get average
     * 
     * Example:
     * Input: [5.5 kWh, 6.2 kWh, 4.8 kWh]
     * Sum: 5.5 + 6.2 + 4.8 = 16.5
     * Count: 3
     * Average: 16.5 / 3 = 5.5 kWh
     * 
     * @param electricityReadings List of all readings
     * @return Average reading value as BigDecimal
     */
    private BigDecimal calculateAverageReading(List<ElectricityReading> electricityReadings) {
        // STEP 1: Create stream and sum all readings
        // Average power consumption across the sample window.
        BigDecimal summedReadings = electricityReadings.stream()
                // Extract just the reading value (ignore timestamp)
                .map(ElectricityReading::reading)
                // Accumulate into a single sum
                // Start with BigDecimal.ZERO
                // For each reading, add it to accumulator: reading + accumulator
                .reduce(BigDecimal.ZERO, (reading, accumulator) -> reading.add(accumulator));

        // STEP 2: Divide sum by count to get average
        // BigDecimal.valueOf(electricityReadings.size()) converts count to BigDecimal
        // RoundingMode.HALF_UP means standard rounding (0.5 rounds up)
        return summedReadings.divide(BigDecimal.valueOf(electricityReadings.size()), RoundingMode.HALF_UP);
    }

    /**
     * Calculates the time ELAPSED between first and last reading (in hours).
     * 
     * Why this matters:
     * - Electricity is charged per kWh (kilowatt-HOURS)
     * - To calculate cost, we need to know the TIME PERIOD of consumption
     * - Duration = Last reading time - First reading time
     * 
     * Steps:
     * 1. Find earliest timestamp (when measurement started)
     * 2. Find latest timestamp (when measurement ended)
     * 3. Calculate difference in seconds
     * 4. Convert to hours (divide by 3600)
     * 
     * Example:
     * Reading 1: 2024-01-01 10:00:00
     * Reading 2: 2024-01-01 12:00:00
     * Duration: 2 hours = 7200 seconds
     * Return: 2.0 (hours)
     * 
     * Important: All readings must have DIFFERENT timestamps
     * If all timestamps are identical (duration = 0), can't calculate rate
     * 
     * @param electricityReadings All readings for this meter
     * @return Time elapsed in hours as BigDecimal
     * @throws IllegalArgumentException if less than 2 readings or all same time
     */
    private BigDecimal calculateTimeElapsed(List<ElectricityReading> electricityReadings) {
        // VALIDATION: Must have at least 2 readings to measure elapsed time
        // The elapsed period is defined by the first and last recorded sample timestamps.
        if (electricityReadings == null || electricityReadings.size() < 2) {
            throw new IllegalArgumentException("At least 2 readings are required to calculate time elapsed");
        }

        // STEP 1: Find the FIRST (earliest) reading by time
        // .stream().min() finds minimum value using given comparator
        // Comparator.comparing(ElectricityReading::time) → compare by timestamp
        // .orElseThrow() → throw exception if not found (shouldn't happen, but defensive)
        ElectricityReading first = electricityReadings.stream()
                .min(Comparator.comparing(ElectricityReading::time))
                .orElseThrow(() -> new IllegalStateException("No readings found"));

        // STEP 2: Find the LAST (latest) reading by time
        // .stream().max() finds maximum value using given comparator
        ElectricityReading last = electricityReadings.stream()
                .max(Comparator.comparing(ElectricityReading::time))
                .orElseThrow(() -> new IllegalStateException("No readings found"));

        // STEP 3: Calculate duration in seconds
        // Duration.between(start, end) calculates time difference
        // .getSeconds() converts to long (number of seconds)
        // Example: 10:00 to 12:00 = 7200 seconds
        long durationSeconds = Duration.between(first.time(), last.time()).getSeconds();
        
        // STEP 4: Validate duration is not zero
        // If duration = 0, all readings have the same timestamp
        // We can't calculate a rate with zero duration (division by zero error)
        if (durationSeconds == 0) {
            throw new IllegalArgumentException("All readings have the same timestamp");
        }

        // STEP 5: Convert seconds to hours and return
        // durationSeconds / 3600.0 = hours
        // Example: 7200 / 3600 = 2.0 hours
        // Return as BigDecimal for precision
        return BigDecimal.valueOf(durationSeconds / 3600.0);
    }
}
