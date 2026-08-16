package uk.tw.energy.domain;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * Represents one smart-meter sample.
 *
 * The reading is recorded in kW and is associated with the exact timestamp when it was captured.
 *
 * @param time the instant at which the reading was recorded
 * @param reading the power consumption in kW at that moment
 */
public record ElectricityReading(Instant time, BigDecimal reading) {

}
