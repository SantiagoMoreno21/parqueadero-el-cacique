package co.edu.upc.parking.services;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import co.edu.upc.parking.data.LoadedTickets;
import co.edu.upc.parking.data.TicketRepositoryPort;
import co.edu.upc.parking.entities.ChargeDetail;
import co.edu.upc.parking.entities.ClosingSummary;
import co.edu.upc.parking.entities.Ticket;
import co.edu.upc.parking.entities.VehicleType;
import co.edu.upc.parking.entities.exceptions.BusinessRuleException;
import co.edu.upc.parking.entities.exceptions.NoSpotException;
import co.edu.upc.parking.entities.exceptions.VehicleNotFoundException;
import co.edu.upc.parking.entities.exceptions.VehicleAlreadyInsideException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class ParkingServiceTest {

    /** Fake repository: tests the service without touching files (that is why the port exists). */
    static class InMemoryRepository implements TicketRepositoryPort {
        List<Ticket> saved = new ArrayList<>();
        int last;
        ClosingSummary closing;

        @Override
        public LoadedTickets load() {
            return new LoadedTickets(saved, last, List.of(), false);
        }

        @Override
        public void save(Collection<Ticket> tickets, int lastNumber) {
            saved = new ArrayList<>(tickets);
            last = lastNumber;
        }

        @Override
        public void saveClosing(ClosingSummary summary) {
            closing = summary;
        }
    }

    private InMemoryRepository repo;
    private ParkingService service;

    private static LocalDateTime t(int day, int time, int min) {
        return LocalDateTime.of(2026, 12, day, time, min);
    }

    @BeforeEach
    void prepare() {
        repo = new InMemoryRepository();
        service = new ParkingService(repo, new FareCalculator());
    }

    @Test
    void sequenceNeverRepeatsEvenIfCancelled() {
        Ticket a = service.registerEntry("abc-123", VehicleType.CAR, false, t(5, 8, 0));
        service.cancel("ABC123", t(5, 8, 5));
        Ticket b = service.registerEntry("ABC 123", VehicleType.CAR, false, t(5, 9, 0));
        assertEquals("T-0001", a.id());
        assertEquals("T-0002", b.id());
    }

    @Test
    void noDoubleEntryButAllowsReentryAfterExit() {
        service.registerEntry("ABC123", VehicleType.CAR, false, t(5, 8, 0));
        assertThrows(VehicleAlreadyInsideException.class,
                () -> service.registerEntry("abc-123", VehicleType.CAR, false, t(5, 8, 5)));
        service.registerExit("ABC123", t(5, 9, 0), "");
        service.registerEntry("ABC123", VehicleType.CAR, false, t(5, 10, 0));
        assertEquals(1, service.vehiclesInside().size());
    }

    @Test
    void cancelFreesSpotAndDoesNotCharge() {
        service.registerEntry("ABC123", VehicleType.CAR, false, t(5, 8, 0));
        assertEquals(39, service.freeCarSpots());
        service.cancel("ABC123", t(5, 8, 5));
        assertEquals(40, service.freeCarSpots());
        assertTrue(service.findActive("ABC123").isEmpty());
        assertEquals(0, repo.saved.get(0).value());
    }

    @Test
    void exitOfPlateNotInsideWarns() {
        assertThrows(VehicleNotFoundException.class, () -> service.registerExit("ZZZ999", t(5, 8, 0), ""));
        assertThrows(VehicleNotFoundException.class, () -> service.cancel("ZZZ999", t(5, 8, 0)));
    }

    @Test
    void exitBeforeEntryFails() {
        service.registerEntry("ABC123", VehicleType.CAR, false, t(5, 8, 0));
        assertThrows(BusinessRuleException.class, () -> service.registerExit("ABC123", t(5, 7, 0), ""));
        assertEquals(1, service.vehiclesInside().size());
    }

    @Test
    void pickupSharesCarSpotsAndMotorcycleHasItsOwn() {
        service.registerEntry("ABC123", VehicleType.CAR, false, t(5, 8, 0));
        service.registerEntry("JKL456", VehicleType.PICKUP, false, t(5, 8, 0));
        service.registerEntry("XYZ12D", VehicleType.MOTORCYCLE, false, t(5, 8, 0));
        assertEquals(38, service.freeCarSpots());
        assertEquals(24, service.freeMotorcycleSpots());
    }

    @Test
    void noSpotsForCars() {
        for (int i = 0; i < 40; i++) {
            service.registerEntry(String.format("AAA%03d", i), VehicleType.CAR, false, t(5, 8, 0));
        }
        assertThrows(NoSpotException.class,
                () -> service.registerEntry("BBB001", VehicleType.PICKUP, false, t(5, 8, 0)));
        service.registerEntry("XYZ12D", VehicleType.MOTORCYCLE, false, t(5, 8, 0)); // motorcycles are separate
    }

    @Test
    void closingSumsByExitDateAndExcludesCancelled() {
        service.registerEntry("ABC123", VehicleType.CAR, true, t(4, 23, 0));
        service.registerEntry("XYZ12D", VehicleType.MOTORCYCLE, false, t(5, 21, 50));
        service.registerEntry("JKL456", VehicleType.PICKUP, false, t(5, 8, 0));
        service.cancel("JKL456", t(5, 8, 5));
        ChargeDetail car = service.registerExit("ABC123", t(5, 1, 0), "10,0");
        ChargeDetail motorcycle = service.registerExit("XYZ12D", t(5, 22, 20), "");

        ClosingSummary r = service.generateClosing(LocalDate.of(2026, 12, 5));
        assertEquals(1, r.carCount());
        assertEquals(car.total(), r.carValue());
        assertEquals(0, r.pickupCount());
        assertEquals(1, r.motorcycleCount());
        assertEquals(motorcycle.total(), r.motorcycleValue());
        assertEquals("10.0", r.totalKwh().toPlainString());
        assertEquals(9000, r.energyValue());
        assertEquals(car.total() + motorcycle.total(), r.totalValue());
        assertEquals(r, repo.closing);
    }

    @Test
    void closingWithoutMovementsIsGeneratedWithZeros() {
        ClosingSummary r = service.generateClosing(LocalDate.of(2026, 12, 5));
        assertEquals(0, r.totalCount());
        assertEquals(0, r.totalValue());
        assertEquals("0.0", r.totalKwh().toPlainString());
    }

    @Test
    void kwhOnNonElectricVehicleIsRejected() {
        service.registerEntry("ABC123", VehicleType.CAR, false, t(5, 8, 0));
        assertThrows(co.edu.upc.parking.entities.exceptions.InvalidKwhException.class,
                () -> service.registerExit("ABC123", t(5, 9, 0), "5"));
    }

    @Test
    void invalidManualTimeIsRejected() {
        assertThrows(BusinessRuleException.class, () -> ParkingService.readDateTime("31/02/2026 10:00"));
        assertThrows(BusinessRuleException.class, () -> ParkingService.readDateTime("hoy"));
        assertEquals(t(5, 14, 30), ParkingService.readDateTime("05/12/2026 14:30"));
    }
}
