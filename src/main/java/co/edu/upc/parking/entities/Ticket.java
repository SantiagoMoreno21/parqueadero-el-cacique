package co.edu.upc.parking.entities;

import co.edu.upc.parking.entities.exceptions.BusinessRuleException;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.ResolverStyle;

/**
 * Receipt of an entry. It encapsulates the status and its transitions: only an ACTIVE ticket can
 * be closed or cancelled, and never with a time earlier than the entry time.
 */
public final class Ticket {

    /** Mandatory date format (strict: rejects 31/02). */
    public static final DateTimeFormatter DATE_FORMAT =
            DateTimeFormatter.ofPattern("dd/MM/uuuu HH:mm").withResolverStyle(ResolverStyle.STRICT);

    private final String id;
    private final Vehicle vehicle;
    private final LocalDateTime entryTime;
    private LocalDateTime exitTime;
    private BigDecimal kwh;
    private long value;
    private TicketStatus status;

    private Ticket(String id, Vehicle vehicle, LocalDateTime entryTime) {
        this.id = id;
        this.vehicle = vehicle;
        this.entryTime = entryTime;
        this.status = TicketStatus.ACTIVE;
    }

    public static Ticket open(String id, Vehicle vehicle, LocalDateTime entryTime) {
        return new Ticket(id, vehicle, entryTime);
    }

    /** Rebuilds a ticket saved in the file, checking that its fields are consistent. */
    public static Ticket restore(String id, Vehicle vehicle, LocalDateTime entryTime, TicketStatus status,
                                   LocalDateTime exitTime, BigDecimal kwh, long value) {
        Ticket t = new Ticket(id, vehicle, entryTime);
        switch (status) {
            case ACTIVE -> { }
            case CLOSED -> t.close(exitTime, kwh, value);
            case CANCELLED -> t.cancel(exitTime);
        }
        return t;
    }

    public void close(LocalDateTime exitTime, BigDecimal consumedKwh, long chargedValue) {
        requireActive();
        requireNotBefore(exitTime, "La salida no puede ser anterior a la entrada.");
        this.exitTime = exitTime;
        this.kwh = consumedKwh.setScale(1);
        this.value = chargedValue;
        this.status = TicketStatus.CLOSED;
    }

    public void cancel(LocalDateTime cancellationTime) {
        requireActive();
        requireNotBefore(cancellationTime, "La anulación no puede ser anterior a la entrada.");
        this.exitTime = cancellationTime;
        this.kwh = new BigDecimal("0.0");
        this.value = 0;
        this.status = TicketStatus.CANCELLED;
    }

    private void requireActive() {
        if (status != TicketStatus.ACTIVE) {
            throw new BusinessRuleException("El ticket " + id + " ya está " + status + ".");
        }
    }

    private void requireNotBefore(LocalDateTime time, String message) {
        if (time == null || time.isBefore(entryTime)) {
            throw new BusinessRuleException(message);
        }
    }

    /** Sequence number (T-0007 returns 7). */
    public int number() {
        return Integer.parseInt(id.substring(2));
    }

    /** Turns the ticket into an exact line of tickets.csv. */
    public String toCsvLine() {
        String fields = String.join(";", id, vehicle.plate().value(), vehicle.type().csvName(),
                vehicle.isElectric() ? "S" : "N", entryTime.format(DATE_FORMAT));
        return switch (status) {
            case ACTIVE -> fields + ";-;-;-;ACTIVO";
            case CLOSED -> fields + ";" + exitTime.format(DATE_FORMAT) + ";" + kwh.toPlainString() + ";" + value + ";CERRADO";
            case CANCELLED -> fields + ";" + exitTime.format(DATE_FORMAT) + ";0.0;0;ANULADO";
        };
    }

    public String id() { return id; }
    public Vehicle vehicle() { return vehicle; }
    public LocalDateTime entryTime() { return entryTime; }
    public LocalDateTime exitTime() { return exitTime; }
    public BigDecimal kwh() { return kwh; }
    public long value() { return value; }
    public TicketStatus status() { return status; }
    public boolean isActive() { return status == TicketStatus.ACTIVE; }
}
