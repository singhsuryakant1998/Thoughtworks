package uk.tw.energy.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import uk.tw.energy.service.AccountService;
import uk.tw.energy.service.PricePlanService;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * PricePlanComparatorController exposes HTTP endpoints for price comparison.
 * 
 * Responsibilities:
 * 1. Accept HTTP requests for price comparisons
 * 2. Validate request parameters (meter ID, limit)
 * 3. Fetch and calculate costs (via PricePlanService)
 * 4. Return properly formatted JSON responses
 * 5. Return appropriate HTTP status codes
 * 
 * HTTP Endpoints Provided:
 * - GET /price-plans/compare-all/{meterId} → Compare all plans, show current plan
 * - GET /price-plans/recommend/{meterId}?limit=N → Get top N cheapest plans
 * 
 * Error Handling:
 * - 404 NOT FOUND: Meter doesn't exist or has no readings
 * - 400 BAD REQUEST: Invalid input (e.g., limit ≤ 0)
 */
@RestController
@RequestMapping("/price-plans")
public class PricePlanComparatorController {

    // Response JSON keys - used to build response structure
    public final static String PRICE_PLAN_ID_KEY = "pricePlanId";          // Key for current plan
    public final static String PRICE_PLAN_COMPARISONS_KEY = "pricePlanComparisons"; // Key for cost map
    
    // Services this controller depends on (injected by Spring)
    private final PricePlanService pricePlanService;      // Calculates costs
    private final AccountService accountService;          // Maps meters to plans

    public PricePlanComparatorController(PricePlanService pricePlanService, AccountService accountService) {
        this.pricePlanService = pricePlanService;
        this.accountService = accountService;
    }

    /**
     * HTTP Endpoint: GET /price-plans/compare-all/{smartMeterId}
     * 
     * Purpose: Compare electricity costs across ALL available price plans for a meter.
     * 
     * What it does:
     * 1. Takes a meter ID from URL (e.g., /compare-all/smart-meter-0)
     * 2. Verifies meter is in the system (mapped to a price plan)
     * 3. Calculates cost for EVERY price plan
     * 4. Returns the comparison with the meter's current assigned plan
     * 
     * Response Example:
     * {
     *   "pricePlanId": "price-plan-0",           // Current plan for this meter
     *   "pricePlanComparisons": {
     *     "price-plan-0": £29.25,               // Cost with current plan
     *     "price-plan-1": £5.85,                // Cost with plan 1
     *     "price-plan-2": £2.925                // Cost with plan 2
     *   }
     * }
     * 
     * Error Cases:
     * - 404 NOT FOUND: Meter doesn't exist in account system
     * - 404 NOT FOUND: Meter has no readings or insufficient readings
     * 
     * @param smartMeterId The meter ID to compare (from URL path)
     * @return ResponseEntity with comparison data or 404 if not found
     */
    @GetMapping("/compare-all/{smartMeterId}")
    public ResponseEntity<Map<String, Object>> calculatedCostForEachPricePlan(@PathVariable String smartMeterId) {
        // STEP 1: Verify this meter exists in the account system
        // Each meter MUST be mapped to a price plan in the configuration
        // This is the meter's "current" or "assigned" plan
        String pricePlanId = accountService.getPricePlanIdForSmartMeterId(smartMeterId);
        
        // STEP 2: If meter not found in account system, return 404
        // A meter without a mapped price plan is not a valid comparison scenario.
        if (pricePlanId == null) {
            // Return HTTP 404 NOT FOUND
            // Reason: This meter doesn't have an account in the system
            return ResponseEntity.notFound().build();
        }

        // STEP 3: Calculate cost for EVERY price plan
        // This calls PricePlanService which:
        // - Fetches all readings for the meter
        // - Validates minimum 2 readings exist
        // - Calculates cost = (average / time) × rate
        // - Returns Optional containing Map<PlanName, Cost>
        Optional<Map<String, BigDecimal>> consumptionsForPricePlans =
                pricePlanService.getConsumptionCostOfElectricityReadingsForEachPricePlan(smartMeterId);

        // STEP 4: Check if calculation succeeded
        if (!consumptionsForPricePlans.isPresent()) {
            // Return HTTP 404 NOT FOUND
            // Reason: No readings found or insufficient data (less than 2 readings)
            return ResponseEntity.notFound().build();
        }

        // STEP 5: Build JSON response with current plan ID and all costs
        Map<String, Object> pricePlanComparisons = new HashMap<>();
        
        // Add the meter's current/assigned price plan
        pricePlanComparisons.put(PRICE_PLAN_ID_KEY, pricePlanId);
        
        // Add the cost breakdown for all plans
        pricePlanComparisons.put(PRICE_PLAN_COMPARISONS_KEY, consumptionsForPricePlans.get());

        // STEP 6: Return HTTP 200 OK with response
        return ResponseEntity.ok(pricePlanComparisons);
    }

    /**
     * HTTP Endpoint: GET /price-plans/recommend/{smartMeterId}?limit=N
     * 
     * Purpose: Get TOP N cheapest price plans for a meter (sorted cheapest first).
     * 
     * What it does:
     * 1. Takes meter ID from URL
     * 2. Validates optional limit parameter (if provided, must be > 0)
     * 3. Calculates costs for all plans
     * 4. SORTS by cost (cheapest first)
     * 5. LIMITS to N results if limit parameter provided
     * 6. Returns sorted list
     * 
     * Query Parameters:
     * - limit (optional): How many plans to return
     *   - If not provided: returns all plans sorted
     *   - If provided: returns top N cheapest plans
     *   - Example: /recommend/smart-meter-0?limit=2 → top 2 cheapest
     * 
     * Response Example:
     * [
     *   {"key": "price-plan-2", "value": £2.925},      // Cheapest
     *   {"key": "price-plan-1", "value": £5.85},       // 2nd cheapest
     *   {"key": "price-plan-0", "value": £29.25}       // Most expensive
     * ]
     * 
     * If limit=2 is provided, response would only include first 2 items (top 2 cheapest).
     * 
     * Error Cases:
     * - 400 BAD REQUEST: limit ≤ 0 (e.g., ?limit=-5 or ?limit=0)
     * - 404 NOT FOUND: Meter doesn't exist or has no readings
     * 
     * @param smartMeterId The meter ID to get recommendations for
     * @param limit Optional maximum number of plans to return
     * @return ResponseEntity with sorted plans or 400/404 if error
     */
    @GetMapping("/recommend/{smartMeterId}")
    public ResponseEntity<List<Map.Entry<String, BigDecimal>>> recommendCheapestPricePlans(
            @PathVariable String smartMeterId,
            @RequestParam(value = "limit", required = false) Integer limit) {
        
        // STEP 1: Validate the limit parameter
        // A limit of zero or less is invalid for a recommendation request.
        // Why invalid? Can't recommend 0 plans (meaningless) or -5 plans (nonsensical)
        if (limit != null && limit <= 0) {
            // Return HTTP 400 BAD REQUEST
            // Reason: Client sent invalid parameter (limit must be positive integer)
            return ResponseEntity.badRequest().build();
        }

        // STEP 2: Calculate costs for all price plans
        // (Same calculation as compare-all endpoint)
        // Build the ordering from the cheapest tariff to the most expensive one.
        Optional<Map<String, BigDecimal>> consumptionsForPricePlans =
                pricePlanService.getConsumptionCostOfElectricityReadingsForEachPricePlan(smartMeterId);

        // STEP 3: If calculation failed, return 404
        if (!consumptionsForPricePlans.isPresent()) {
            return ResponseEntity.notFound().build();
        }

        // STEP 4: Convert Map into List of entries (plan name → cost pairs)
        // Why convert? Maps don't have a guaranteed order, lists do
        // Example: {"price-plan-0": 29.25, "price-plan-1": 5.85, "price-plan-2": 2.925}
        // → [("price-plan-0", 29.25), ("price-plan-1", 5.85), ("price-plan-2", 2.925)]
        List<Map.Entry<String, BigDecimal>> recommendations = 
                new ArrayList<>(consumptionsForPricePlans.get().entrySet());

        // STEP 5: SORT the list by cost (VALUE), ascending order (cheapest first)
        // Comparator.comparing(Map.Entry<String, BigDecimal>::getValue)
        // This means: "Compare entries by their cost value"
        // Ascending order = lowest to highest = cheapest to most expensive
        // Before: [("price-plan-0", 29.25), ("price-plan-1", 5.85), ("price-plan-2", 2.925)]
        // After:  [("price-plan-2", 2.925), ("price-plan-1", 5.85), ("price-plan-0", 29.25)]
        recommendations.sort(Comparator.comparing(Map.Entry<String, BigDecimal>::getValue));

        // STEP 6: Apply limit if provided
        // If limit parameter was given AND it's less than total plans available:
        // Keep only first 'limit' items
        // subList(0, limit) extracts items from index 0 to limit-1
        if (limit != null && limit < recommendations.size()) {
            // Example: recommendations has 3 items, limit=2
            // subList(0, 2) returns only items 0 and 1 (first 2 cheapest plans)
            recommendations = recommendations.subList(0, limit);
        }
        // If limit is not provided, keep all items (no limit applied)
        // If limit is greater than available plans, keep all items anyway

        // STEP 7: Return HTTP 200 OK with sorted and limited list
        // Response contains only the plans needed, in cheapest-first order
        return ResponseEntity.ok(recommendations);
    }
}
