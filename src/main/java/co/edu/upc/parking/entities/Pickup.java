package co.edu.upc.parking.entities;

/**
 * Pickup: a big car. It takes a car spot, pays 25 % more ($1,500 per fraction) and its
 * maximum is $30,000. It has no electric agreement: even if it arrives electric it is registered as normal.
 */
public class Pickup extends Car {

    public Pickup(String plate) {
        super(plate, false);
    }

    @Override
    public VehicleType type() {
        return VehicleType.PICKUP;
    }

    @Override
    public int fractionRate() {
        return super.fractionRate() * 125 / 100;
    }

    @Override
    public int maximumPer24Hours() {
        return 30_000;
    }

    @Override
    public boolean acceptsElectricAgreement() {
        return false;
    }
}
