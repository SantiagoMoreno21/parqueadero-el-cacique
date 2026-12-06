package co.edu.upc.parking.entities.exceptions;

/** The plate does not match the format of the vehicle type. */
public class InvalidPlateException extends ParkingException {

    public InvalidPlateException(String message) {
        super(message);
    }
}
