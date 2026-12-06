package co.edu.upc.parking.entities;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import co.edu.upc.parking.entities.exceptions.InvalidPlateException;
import org.junit.jupiter.api.Test;

class PlateTest {

    @Test
    void hyphenSpacesAndLowercaseAreTheSamePlate() {
        assertEquals(new Car("abc-123", false).plate(), new Car("ABC 123", false).plate());
        assertEquals("ABC123", new Car("  abc-123 ", false).plate().value());
    }

    @Test
    void enyeLetterDoesNotExist() {
        assertThrows(InvalidPlateException.class, () -> new Car("ÑBC123", false));
    }

    @Test
    void motorcycleRequiresFinalLetterAndCarDoesNot() {
        assertThrows(InvalidPlateException.class, () -> new Car("ABC12D", false));
        assertThrows(InvalidPlateException.class, () -> new Motorcycle("ABC123", false));
        assertEquals("ABC12D", new Motorcycle("abc-12d", false).plate().value());
    }

    @Test
    void emptyPlateIsRejected() {
        assertThrows(InvalidPlateException.class, () -> new Car("   ", false));
    }

    @Test
    void pickupIsNeverElectricAndOccupiesCarSpot() {
        Vehicle v = Vehicle.create(VehicleType.PICKUP, "JKL456", true);
        assertEquals(false, v.isElectric());
        assertEquals(true, v.occupiesCarSpot());
        assertEquals(1500, v.fractionRate());
    }
}
