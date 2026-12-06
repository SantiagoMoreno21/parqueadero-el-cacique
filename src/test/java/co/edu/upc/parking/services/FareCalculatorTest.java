package co.edu.upc.parking.services;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import co.edu.upc.parking.entities.Pickup;
import co.edu.upc.parking.entities.Car;
import co.edu.upc.parking.entities.ChargeDetail;
import co.edu.upc.parking.entities.Motorcycle;
import co.edu.upc.parking.entities.Vehicle;
import co.edu.upc.parking.entities.exceptions.BusinessRuleException;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;

class FareCalculatorTest {

    private final FareCalculator calculator = new FareCalculator();

    private static LocalDateTime t(int day, int time, int min) {
        return LocalDateTime.of(2026, 12, day, time, min);
    }

    private ChargeDetail charge(Vehicle v, LocalDateTime in, LocalDateTime out, String kwh) {
        return calculator.calculate(v, in, out, new BigDecimal(kwh));
    }

    @Test
    void pdfCase1_tenMinutesAreFree() {
        assertEquals(0, charge(new Car("ABC123", false), t(5, 7, 0), t(5, 7, 10), "0.0").total());
    }

    @Test
    void pdfCase2_normalCar() {
        ChargeDetail d = charge(new Car("ABC123", false), t(5, 7, 30), t(5, 9, 10), "0.0");
        assertEquals(7, d.fractions());
        assertEquals(8400, d.total());
    }

    @Test
    void pdfCase3_motorcycleWithNightFraction() {
        ChargeDetail d = charge(new Motorcycle("ABC12D", false), t(5, 21, 50), t(5, 22, 20), "0.0");
        assertEquals(2, d.fractions());
        assertEquals(1, d.nightFractions());
        assertEquals(1320, d.grossParking());
        assertEquals(1350, d.total());
    }

    @Test
    void pdfCase4_electricCarWithEnergy() {
        ChargeDetail d = charge(new Car("ABC123", true), t(5, 10, 0), t(5, 12, 15), "12.5");
        assertEquals(10800, d.grossParking());
        assertEquals(5400, d.discount());
        assertEquals(11250, d.energy());
        assertEquals(16650, d.total());
    }

    @Test
    void exceedingTenMinutesChargesFromMinuteZero() {
        assertEquals(1200, charge(new Car("ABC123", false), t(5, 7, 0), t(5, 7, 11), "0.0").total());
    }

    @Test
    void exitingBeforeEnteringFails() {
        assertThrows(BusinessRuleException.class,
                () -> charge(new Car("ABC123", false), t(5, 8, 0), t(5, 7, 59), "0.0"));
    }

    @Test
    void nightPickupChargesEighteenHundredPerFraction() {
        ChargeDetail d = charge(new Pickup("JKL456"), t(5, 23, 0), t(5, 23, 30), "0.0");
        assertEquals(2, d.nightFractions());
        assertEquals(3600, d.total());
    }

    @Test
    void electricPickupPaysAsNormal() {
        Vehicle v = Vehicle.create(co.edu.upc.parking.entities.VehicleType.PICKUP, "JKL456", true);
        assertEquals(3000, charge(v, t(5, 8, 0), t(5, 8, 30), "0.0").total());
    }

    @Test
    void weekendStayCapsEach24HourWindow() {
        // 50 h = windows of 24 h, 24 h and 2 h: 25,000 + 25,000 + (8 fractions x 1,200 = 9,600)
        ChargeDetail d = charge(new Car("ABC123", false), t(5, 8, 0), t(7, 10, 0), "0.0");
        assertEquals(59_600, d.grossParking());
        assertEquals(59_600, d.total());
    }

    @Test
    void electricDiscountAppliesAfterMaximums() {
        ChargeDetail d = charge(new Motorcycle("ABC12D", true), t(5, 8, 0), t(6, 8, 0), "0.0");
        assertEquals(10_000, d.grossParking());
        assertEquals(5_000, d.total());
    }

    @Test
    void roundsOnlyOnceAtTheEnd() {
        // motorcycle 1 night fraction = 720 -> 750
        assertEquals(750, charge(new Motorcycle("ABC12D", false), t(5, 22, 0), t(5, 22, 15), "0.0").total());
    }
}
