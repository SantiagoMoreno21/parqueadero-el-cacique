package co.edu.upc.parking.data;

import co.edu.upc.parking.entities.ClosingSummary;
import co.edu.upc.parking.entities.Ticket;
import java.util.Collection;

/**
 * Persistence port: the services layer only knows this interface, not whether the data
 * lives in a CSV, in memory (tests) or somewhere else.
 */
public interface TicketRepositoryPort {

    /** Loads everything saved. Never returns null. */
    LoadedTickets load();

    /** Saves ALL tickets and the last sequence number issued (called after every operation). */
    void save(Collection<Ticket> tickets, int lastNumber);

    /** Writes the cash-closing file of one day. */
    void saveClosing(ClosingSummary summary);
}
