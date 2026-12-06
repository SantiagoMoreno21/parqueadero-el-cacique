package co.edu.upc.parking.entities;

/** Motorcycle: $600 per fraction, maximum $10,000 per 24 hours, its own motorcycle spot. */
public class Motorcycle extends Vehicle {

    public Motorcycle(String plate, boolean electric) {
        super(Plate.of(plate, Plate.MOTORCYCLE_FORMAT), electric);
    }

    @Override
    public VehicleType type() {
        return VehicleType.MOTORCYCLE;
    }

    @Override
    public int fractionRate() {
        return 600;
    }

    @Override
    public int maximumPer24Hours() {
        return 10_000;
    }

    @Override
    public boolean occupiesCarSpot() {
        return false;
    }
}
