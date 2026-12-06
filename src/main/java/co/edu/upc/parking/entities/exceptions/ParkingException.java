package co.edu.upc.parking.entities.exceptions;

/**
 * Root of the parking lot's business errors. The presentation layer only needs to
 * catch this class to show a clear message without closing the application.
 */
public class ParkingException extends RuntimeException {

    public ParkingException(String message) {
        super(message);
    }

    public ParkingException(String message, Throwable cause) {
        super(message, cause);
    }
}
