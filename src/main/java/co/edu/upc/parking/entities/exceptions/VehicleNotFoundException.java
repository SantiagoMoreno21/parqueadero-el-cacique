package co.edu.upc.parking.entities.exceptions;

/** An exit or cancellation was requested for a plate that is not inside. */
public class VehicleNotFoundException extends ParkingException {

    public VehicleNotFoundException(String message) {
        super(message);
    }
}
