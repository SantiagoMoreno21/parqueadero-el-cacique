package co.edu.upc.parking.services;

import co.edu.upc.parking.data.LoadedTickets;
import co.edu.upc.parking.data.TicketRepositoryPort;
import co.edu.upc.parking.entities.ChargeDetail;
import co.edu.upc.parking.entities.TicketStatus;
import co.edu.upc.parking.entities.Plate;
import co.edu.upc.parking.entities.ClosingSummary;
import co.edu.upc.parking.entities.Ticket;
import co.edu.upc.parking.entities.VehicleType;
import co.edu.upc.parking.entities.Vehicle;
import co.edu.upc.parking.entities.exceptions.BusinessRuleException;
import co.edu.upc.parking.entities.exceptions.NoSpotException;
import co.edu.upc.parking.entities.exceptions.VehicleNotFoundException;
import co.edu.upc.parking.entities.exceptions.VehicleAlreadyInsideException;
import java.math.BigDecimal;
import java.time.DateTimeException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Brain of the business: spots, sequence numbers, entries, exits, cancellations and cash closing.
 * It knows nothing about JavaFX or files: it talks to the {@link TicketRepositoryPort}.
 */
public class ParkingService {

    public static final int CAR_SPOTS = 40;
    public static final int MOTORCYCLE_SPOTS = 25;

    private final TicketRepositoryPort repository;
    private final FareCalculator calculator;
    private final List<Ticket> tickets = new ArrayList<>();
    private final List<String> loadNotices;
    private int lastNumber;

    public ParkingService(TicketRepositoryPort repository, FareCalculator calculator) {
        this.repository = repository;
        this.calculator = calculator;
        LoadedTickets loaded = repository.load();
        this.tickets.addAll(loaded.tickets());
        this.lastNumber = loaded.lastNumber();
        this.loadNotices = List.copyOf(loaded.notices());
        if (loaded.needsRewrite()) {
            persist();
        }
    }

    /** Messages the screen must show on opening (for example, an invalid file that was backed up). */
    public List<String> loadNotices() {
        return loadNotices;
    }

    /** Reads "dd/MM/yyyy HH:mm" (the manual time the doorman types). */
    public static LocalDateTime readDateTime(String text) {
        try {
            return LocalDateTime.parse(text == null ? "" : text.trim(), Ticket.DATE_FORMAT);
        } catch (DateTimeException e) {
            throw new BusinessRuleException("Fecha y hora inválidas. Escríbalas como dd/MM/aaaa HH:mm (ejemplo 05/12/2026 14:30).");
        }
    }

    // ---------------------------------------------------------------- queries

    public List<Ticket> vehiclesInside() {
        return tickets.stream().filter(Ticket::isActive).toList();
    }

    public int freeCarSpots() {
        return CAR_SPOTS - (int) vehiclesInside().stream().filter(t -> t.vehicle().occupiesCarSpot()).count();
    }

    public int freeMotorcycleSpots() {
        return MOTORCYCLE_SPOTS - (int) vehiclesInside().stream().filter(t -> !t.vehicle().occupiesCarSpot()).count();
    }

    public Optional<Ticket> findActive(String typedPlate) {
        String plate;
        try {
            plate = Plate.normalize(typedPlate);
        } catch (RuntimeException e) {
            return Optional.empty();
        }
        return vehiclesInside().stream().filter(t -> t.vehicle().plate().value().equals(plate)).findFirst();
    }

    // ----------------------------------------------------------------- entry

    public Ticket registerEntry(String typedPlate, VehicleType type, boolean electric, LocalDateTime entryTime) {
        Vehicle vehicle = Vehicle.create(type, typedPlate, electric); // validates the plate according to the type
        if (findActive(vehicle.plate().value()).isPresent()) {
            throw new VehicleAlreadyInsideException("El vehículo " + vehicle.plate() + " ya está adentro.");
        }
        if (vehicle.occupiesCarSpot() && freeCarSpots() <= 0) {
            throw new NoSpotException("No hay puestos libres para carros y camionetas.");
        }
        if (!vehicle.occupiesCarSpot() && freeMotorcycleSpots() <= 0) {
            throw new NoSpotException("No hay puestos libres para motos.");
        }
        lastNumber++; // the sequence number is spent even if saving fails later: that way it never repeats
        Ticket ticket = Ticket.open(String.format("T-%04d", lastNumber), vehicle, entryTime.truncatedTo(ChronoUnit.MINUTES));
        tickets.add(ticket);
        try {
            persist();
        } catch (RuntimeException e) {
            tickets.remove(ticket);
            throw e;
        }
        return ticket;
    }

    // -------------------------------------------------------------------- exit

    /** Calculates the account without closing the ticket (preview). */
    public ChargeDetail calculateAccount(String typedPlate, LocalDateTime exitTime, String typedKwh) {
        Ticket ticket = activeOrFails(typedPlate);
        BigDecimal kwh = KwhReader.read(typedKwh, ticket.vehicle().hasElectricDiscount());
        return calculator.calculate(ticket.vehicle(), ticket.entryTime(), exitTime.truncatedTo(ChronoUnit.MINUTES), kwh);
    }

    public ChargeDetail registerExit(String typedPlate, LocalDateTime exitTime, String typedKwh) {
        Ticket ticket = activeOrFails(typedPlate);
        LocalDateTime time = exitTime.truncatedTo(ChronoUnit.MINUTES);
        ChargeDetail detail = calculateAccount(typedPlate, time, typedKwh);
        ticket.close(time, detail.kwh(), detail.total());
        persist();
        return detail;
    }

    // ------------------------------------------------------------- cancellation

    public Ticket cancel(String typedPlate, LocalDateTime time) {
        Ticket ticket = activeOrFails(typedPlate);
        ticket.cancel(time.truncatedTo(ChronoUnit.MINUTES));
        persist();
        return ticket;
    }

    // ------------------------------------------------------------------ closing

    /** Adds up the CLOSED tickets whose exit falls on {@code date} and writes the closing file. */
    public ClosingSummary generateClosing(LocalDate date) {
        int[] count = new int[VehicleType.values().length];
        long[] value = new long[VehicleType.values().length];
        BigDecimal totalKwh = new BigDecimal("0.0");
        for (Ticket t : tickets) {
            if (t.status() == TicketStatus.CLOSED && t.exitTime().toLocalDate().equals(date)) {
                int i = t.vehicle().type().ordinal();
                count[i]++;
                value[i] += t.value();
                totalKwh = totalKwh.add(t.kwh());
            }
        }
        long energyValue = totalKwh.movePointRight(1).longValueExact() * (EnergyRule.PESOS_PER_KWH / 10);
        ClosingSummary summary = new ClosingSummary(date,
                count[VehicleType.CAR.ordinal()], value[VehicleType.CAR.ordinal()],
                count[VehicleType.PICKUP.ordinal()], value[VehicleType.PICKUP.ordinal()],
                count[VehicleType.MOTORCYCLE.ordinal()], value[VehicleType.MOTORCYCLE.ordinal()],
                totalKwh, energyValue);
        repository.saveClosing(summary);
        return summary;
    }

    // ----------------------------------------------------------------- internal

    private Ticket activeOrFails(String typedPlate) {
        String plate = Plate.normalize(typedPlate); // throws InvalidPlateException if it is empty
        return findActive(plate).orElseThrow(() -> new VehicleNotFoundException(
                "La placa " + plate + " no está adentro del parqueadero."));
    }

    private void persist() {
        repository.save(tickets, lastNumber);
    }
}
