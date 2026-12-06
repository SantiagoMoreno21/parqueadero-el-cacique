package co.edu.upc.parking.entities.exceptions;

/** The plate already has an ACTIVE ticket: the entry cannot be registered twice. */
public class VehicleAlreadyInsideException extends ParkingException {

    public VehicleAlreadyInsideException(String message) {
        super(message);
    }
}
