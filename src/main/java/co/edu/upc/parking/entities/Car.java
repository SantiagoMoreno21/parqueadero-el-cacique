package co.edu.upc.parking.entities;

/** Car: $1,200 per fraction, maximum $25,000 per 24 hours. */
public class Car extends Vehicle {

    public Car(String plate, boolean electric) {
        super(Plate.of(plate, Plate.CAR_FORMAT), electric);
    }

    @Override
    public VehicleType type() {
        return VehicleType.CAR;
    }

    @Override
    public int fractionRate() {
        return 1200;
    }

    @Override
    public int maximumPer24Hours() {
        return 25_000;
    }
}
