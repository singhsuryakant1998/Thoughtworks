package uk.tw.energy.builders;

import uk.tw.energy.domain.ElectricityReading;
import uk.tw.energy.domain.MeterReadings;
import uk.tw.energy.generator.ElectricityReadingsGenerator;

import java.util.ArrayList;
import java.util.List;

public class MeterReadingsBuilder {

    // Default value used when tests do not provide an explicit meter ID.
    private static final String DEFAULT_METER_ID = "id";

    private String smartMeterId = DEFAULT_METER_ID;
    private List<ElectricityReading> electricityReadings = new ArrayList<>();

    // Allows tests to override the default meter ID for a specific scenario.
    public MeterReadingsBuilder setSmartMeterId(String smartMeterId) {
        this.smartMeterId = smartMeterId;
        return this;
    }

    // Generates a default batch of five readings for convenience in tests.
    public MeterReadingsBuilder generateElectricityReadings() {
        return generateElectricityReadings(5);
    }

    // Produces a batch of readings of the requested size using the shared generator utility.
    public MeterReadingsBuilder generateElectricityReadings(int number) {
        ElectricityReadingsGenerator readingsBuilder = new ElectricityReadingsGenerator();
        this.electricityReadings = readingsBuilder.generate(number);
        return this;
    }

    // Builds the final payload object used by controller tests.
    public MeterReadings build() {
        return new MeterReadings(smartMeterId, electricityReadings);
    }
}
