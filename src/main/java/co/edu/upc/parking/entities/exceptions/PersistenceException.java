package co.edu.upc.parking.entities.exceptions;

/** Reading or writing the data files failed. */
public class PersistenceException extends ParkingException {

    public PersistenceException(String message, Throwable cause) {
        super(message, cause);
    }
}
