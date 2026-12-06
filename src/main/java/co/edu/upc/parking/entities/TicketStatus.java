package co.edu.upc.parking.entities;

/** Life cycle of a ticket: ACTIVE -> CLOSED (exit) or ACTIVE -> CANCELLED (doorman's mistake). */
public enum TicketStatus {
    ACTIVE("ACTIVO"),
    CLOSED("CERRADO"),
    CANCELLED("ANULADO");

    private final String csvName;

    TicketStatus(String csvName) {
        this.csvName = csvName;
    }

    /** Text used in tickets.csv and in user messages. */
    public String csvName() {
        return csvName;
    }

    /** Reads the CSV text; throws {@link IllegalArgumentException} if it is not a known status. */
    public static TicketStatus fromCsv(String text) {
        for (TicketStatus status : values()) {
            if (status.csvName.equals(text)) {
                return status;
            }
        }
        throw new IllegalArgumentException("Unknown ticket status: " + text);
    }

    @Override
    public String toString() {
        return csvName;
    }
}
