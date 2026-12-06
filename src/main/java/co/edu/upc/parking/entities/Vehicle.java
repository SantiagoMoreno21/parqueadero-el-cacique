package co.edu.upc.parking.entities;

/**
 * Abstraction of a vehicle. Each subclass brings its own rules (rate, 24 h cap,
 * spot type and electric agreement) so the rest of the system treats all of them
 * polymorphically, without asking "if it is a car... if it is a motorcycle...".
 */
public abstract class Vehicle {

    private final Plate plate;
    private final boolean electric;

    protected Vehicle(Plate plate, boolean electric) {
        this.plate = plate;
        this.electric = electric;
    }

    /** The only place that picks the subclass from the type (for example, when reading the file). */
    public static Vehicle create(VehicleType type, String plate, boolean electric) {
        return switch (type) {
            case CAR -> new Car(plate, electric);
            case PICKUP -> new Pickup(plate);
            case MOTORCYCLE -> new Motorcycle(plate, electric);
        };
    }

    public abstract VehicleType type();

    /** Pesos per 15-minute fraction during the day. */
    public abstract int fractionRate();

    /** Maximum to charge for each 24-hour window counted from the entry. */
    public abstract int maximumPer24Hours();

    /** A pickup, like a car, takes a car spot; a motorcycle does not. */
    public boolean occupiesCarSpot() {
        return true;
    }

    /** The agreement with the Mayor's Office only applies to cars and motorcycles. */
    public boolean acceptsElectricAgreement() {
        return true;
    }

    public Plate plate() {
        return plate;
    }

    /** Whether the vehicle is registered as electric (a pickup never is). */
    public boolean isElectric() {
        return electric;
    }

    /** 50 % parking discount: it requires being electric and a type that accepts the agreement. */
    public boolean hasElectricDiscount() {
        return electric && acceptsElectricAgreement();
    }
}
