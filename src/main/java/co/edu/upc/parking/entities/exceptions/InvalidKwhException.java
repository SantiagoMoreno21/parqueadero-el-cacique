package co.edu.upc.parking.entities.exceptions;

/** The typed kWh are not valid (format, range or non-electric vehicle). */
public class InvalidKwhException extends ParkingException {

    public InvalidKwhException(String message) {
        super(message);
    }
}
