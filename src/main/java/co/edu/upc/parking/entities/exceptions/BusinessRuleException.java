package co.edu.upc.parking.entities.exceptions;

/** Violation of a general business rule (for example, leaving before having entered). */
public class BusinessRuleException extends ParkingException {

    public BusinessRuleException(String message) {
        super(message);
    }
}
