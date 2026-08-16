package uk.tw.energy.controller;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import uk.tw.energy.domain.ElectricityReading;
import uk.tw.energy.domain.MeterReadings;
import uk.tw.energy.service.MeterReadingService;

import java.util.List;
import java.util.Optional;

/**
 * MeterReadingController handles HTTP endpoints for storing and retrieving smart meter data.
 * 
 * Smart Meter Overview:
 * - A smart meter is a device that measures electricity consumption
 * - It records consumption readings at regular intervals (e.g., every hour)
 * - Each reading = {timestamp, power consumption in kWh}
 * - Multiple readings over time allow us to calculate costs and consumption patterns
 * 
 * Responsibilities:
 * 1. Accept HTTP requests to store new meter readings
 * 2. Validate input (meter ID + readings must not be null/empty)
 * 3. Accept HTTP requests to retrieve stored readings
 * 4. Return appropriate HTTP status codes
 * 
 * HTTP Endpoints Provided:
 * - POST /readings/store → Store new meter readings
 * - GET /readings/read/{meterId} → Retrieve stored readings for a meter
 * 
 * Data Flow:
 * 1. Client sends JSON with meter ID + readings
 * 2. Spring deserializes JSON → MeterReadings object
 * 3. Controller validates the data
 * 4. If valid: Store in MeterReadingService (in-memory HashMap)
 * 5. Return HTTP 200 OK or error status
 * 
 * Note: This is the DATA INPUT layer. The actual cost calculation happens in PricePlanService.
 */
@RestController
@RequestMapping("/readings")
public class MeterReadingController {

    // Service that handles the actual storage/retrieval of meter readings
    private final MeterReadingService meterReadingService;

    public MeterReadingController(MeterReadingService meterReadingService) {
        this.meterReadingService = meterReadingService;
    }

    /**
     * HTTP Endpoint: POST /readings/store
     * 
     * Purpose: Store new electricity readings for a smart meter.
     * 
     * What it does:
     * 1. Accepts JSON request body containing meter ID + readings
     * 2. Validates that both meter ID and readings are present (not null/empty)
     * 3. If valid: Stores readings in memory (appends to existing readings)
     * 4. Returns HTTP 200 OK on success, HTTP 500 on validation failure
     * 
     * Request Format (JSON):
     * {
     *   "smartMeterId": "smart-meter-0",
     *   "electricityReadings": [
     *     {"time": "2024-01-01T10:00:00Z", "reading": 5.5},
     *     {"time": "2024-01-01T11:00:00Z", "reading": 6.2}
     *   ]
     * }
     * 
     * Important: Multiple submissions for same meter are APPENDED, not replaced
     * Example:
     * - First POST: meter-0 gets [5.5, 6.2]
     * - Second POST: meter-0 gets [4.8]
     * - Result: meter-0 has [5.5, 6.2, 4.8] (all readings preserved)
     * 
     * Error Cases:
     * - 500 INTERNAL_SERVER_ERROR: meter ID is null or empty
     * - 500 INTERNAL_SERVER_ERROR: readings list is null or empty
     * - 500 INTERNAL_SERVER_ERROR: entire request body is null
     * 
     * Validation is strict: BOTH meter ID AND readings must be valid.
     * 
     * @param meterReadings The request payload (deserialized from JSON automatically)
     * @return ResponseEntity with 200 OK or 500 ERROR
     */
    @PostMapping("/store")
    public ResponseEntity<Void> storeReadings(@RequestBody MeterReadings meterReadings) {
        // STEP 1: Validate the input
        // Only persist requests that include a meter ID and at least one reading sample.
        if (!isMeterReadingsValid(meterReadings)) {
            // Validation failed - return HTTP 500 INTERNAL_SERVER_ERROR
            // Why 500? We expected valid input and didn't get it (bad client request)
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }

        // STEP 2: If validation passed, store the readings
        // Extract meter ID and readings from request object
        // Call service to append these readings to the meter's history
        meterReadingService.storeReadings(
                meterReadings.smartMeterId(),          // e.g., "smart-meter-0"
                meterReadings.electricityReadings()    // e.g., [5.5, 6.2, 4.8]
        );

        // STEP 3: Return HTTP 200 OK (success)
        return ResponseEntity.ok().build();
    }

    /**
     * Validates that the request contains valid meter reading data.
     * 
     * Validation Checklist:
     * ✓ Entire request body is not null
     * ✓ Meter ID exists (not null)
     * ✓ Meter ID is not empty string ("")
     * ✓ Readings list exists (not null)
     * ✓ Readings list is not empty (has at least 1 item)
     * 
     * ALL conditions must be true for validation to pass.
     * If ANY condition is false, validation fails and 500 error is returned.
     * 
     * Why these validations?
     * - Meter ID: Identifies which meter this data belongs to (required)
     * - Non-empty ID: Empty string "" is not useful as an identifier
     * - Readings list: Need actual data to store
     * - Non-empty list: At least 1 reading is required for cost calculation
     * 
     * Example Validation Scenarios:
     * 1. meterReadings = null
     *    → Returns false (entire request is missing)
     * 2. smartMeterId = null
     *    → Returns false (can't identify meter)
     * 3. smartMeterId = "" (empty string)
     *    → Returns false (empty string is not a valid ID)
     * 4. electricityReadings = null
     *    → Returns false (no data provided)
     * 5. electricityReadings = [] (empty list)
     *    → Returns false (need at least 1 reading)
     * 6. smartMeterId = "smart-meter-0", electricityReadings = [reading1, reading2]
     *    → Returns true (all validations passed)
     * 
     * @param meterReadings The request to validate
     * @return true if valid (all checks passed), false if invalid
     */
    private boolean isMeterReadingsValid(MeterReadings meterReadings) {
        // CHECK 1: Is the entire request null?
        // The request must provide both a valid meter identifier and at least one sample.
        if (meterReadings == null) {
            return false;  // Fail - no request at all
        }

        // CHECK 2 & 3: Extract and validate meter ID
        String smartMeterId = meterReadings.smartMeterId();
        
        
        // Is meter ID null? Is meter ID empty string?
        // Both are invalid - we need a non-empty string to identify the meter
        if (smartMeterId == null || smartMeterId.isEmpty()) {
            return false;  // Fail - no valid meter ID
        }

        // CHECK 4 & 5: Extract and validate readings list
        List<ElectricityReading> electricityReadings = meterReadings.electricityReadings();
        
        // Is readings list null? Is readings list empty (no items)?
        // Both are invalid - we need at least one reading to store
        if (electricityReadings == null || electricityReadings.isEmpty()) {
            return false;  // Fail - no readings provided
        }

        // ALL checks passed - request is valid
        return true;
    }

    /**
     * HTTP Endpoint: GET /readings/read/{smartMeterId}
     * 
     * Purpose: Retrieve all stored electricity readings for a specific meter.
     * 
     * What it does:
     * 1. Takes meter ID from URL (e.g., /read/smart-meter-0)
     * 2. Queries MeterReadingService to fetch all readings for that meter
     * 3. If readings exist: Returns HTTP 200 with array of readings
     * 4. If no readings: Returns HTTP 404 NOT FOUND
     * 
     * Response Example (200 OK):
     * [
     *   {"time": "2024-01-01T10:00:00Z", "reading": 5.5},
     *   {"time": "2024-01-01T11:00:00Z", "reading": 6.2},
     *   {"time": "2024-01-01T12:00:00Z", "reading": 4.8}
     * ]
     * 
     * Note: Returns ALL readings ever stored for this meter (all historical data).
     * This is used by PricePlanService to calculate costs based on complete history.
     * 
     * No Request Validation Needed:
     * - If meter ID doesn't exist → 404 (no readings to return)
     * - If meter ID exists but has no readings → 404 (no readings to return)
     * 
     * Error Cases:
     * - 404 NOT FOUND: Meter has never been used (no readings stored)
     * - 404 NOT FOUND: Meter exists but was cleared
     * 
     * @param smartMeterId The meter ID to retrieve readings for
     * @return ResponseEntity with array of readings (200) or 404 if not found
     */
    @GetMapping("/read/{smartMeterId}")
    public ResponseEntity<List<ElectricityReading>> readReadings(@PathVariable String smartMeterId) {
        // STEP 1: Query service for readings
        // Return the samples for a given meter when they exist; otherwise signal a missing meter.
        Optional<List<ElectricityReading>> readings = meterReadingService.getReadings(smartMeterId);

        // STEP 2: Return appropriate response based on whether readings were found
        // Ternary operator: condition ? ifTrue : ifFalse
        return readings.isPresent()
                // If readings exist: Return HTTP 200 OK with the data
                ? ResponseEntity.ok(readings.get())
                // If no readings found: Return HTTP 404 NOT FOUND
                : ResponseEntity.notFound().build();
    }
}
