package uk.tw.energy.domain;

import java.util.List;

/**
 * API payload used to submit one batch of readings for a smart meter.
 *
 * @param smartMeterId the identifier of the meter submitting the readings
 * @param electricityReadings the collection of samples captured for that meter
 */
public record MeterReadings(String smartMeterId, List<ElectricityReading> electricityReadings) {

}
