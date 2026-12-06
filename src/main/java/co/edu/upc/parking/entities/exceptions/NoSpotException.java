package co.edu.upc.parking.entities.exceptions;

/** There are no free spots left for the vehicle type. */
public class NoSpotException extends ParkingException {

    public NoSpotException(String message) {
        super(message);
    }
}
