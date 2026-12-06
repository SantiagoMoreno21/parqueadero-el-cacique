package co.edu.upc.parking.data;

import co.edu.upc.parking.entities.Ticket;
import java.util.List;

/**
 * Result of reading the storage.
 *
 * @param tickets      valid tickets
 * @param lastNumber   highest sequence number ever seen (includes damaged lines and backed-up files)
 * @param notices      messages to show the user (for example, a file with an invalid header)
 * @param needsRewrite some lines were discarded: the file should be saved again clean
 */
public record LoadedTickets(List<Ticket> tickets, int lastNumber, List<String> notices, boolean needsRewrite) {

    public static LoadedTickets blank() {
        return new LoadedTickets(List.of(), 0, List.of(), false);
    }
}
