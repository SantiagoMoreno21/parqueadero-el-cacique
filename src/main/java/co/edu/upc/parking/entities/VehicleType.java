package co.edu.upc.parking.entities;

/** Vehicle types accepted by the parking lot. The Spanish name is how they are written in tickets.csv and shown on screen. */
public enum VehicleType {
    CAR("CARRO"),
    PICKUP("CAMIONETA"),
    MOTORCYCLE("MOTO");

    private final String csvName;

    VehicleType(String csvName) {
        this.csvName = csvName;
    }

    /** Text used in tickets.csv and on screen. */
    public String csvName() {
        return csvName;
    }

    /** Reads the CSV text; throws {@link IllegalArgumentException} if it is not a known type. */
    public static VehicleType fromCsv(String text) {
        for (VehicleType type : values()) {
            if (type.csvName.equals(text)) {
                return type;
            }
        }
        throw new IllegalArgumentException("Unknown vehicle type: " + text);
    }

    @Override
    public String toString() {
        return csvName;
    }
}
