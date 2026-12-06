package co.edu.upc.parking.entities;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Cash closing of one day (by EXIT date, cancelled tickets excluded).
 * The values per type already include the energy; {@code energyValue} is informative only.
 */
public record ClosingSummary(LocalDate date,
                            int carCount, long carValue,
                            int pickupCount, long pickupValue,
                            int motorcycleCount, long motorcycleValue,
                            BigDecimal totalKwh, long energyValue) {

    public int totalCount() {
        return carCount + pickupCount + motorcycleCount;
    }

    public long totalValue() {
        return carValue + pickupValue + motorcycleValue;
    }
}
