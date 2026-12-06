package co.edu.upc.parking.services;

import co.edu.upc.parking.entities.Vehicle;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/** Account under construction: fixed input data and results that each {@link ChargeRule} records. */
public final class ChargeAccount {

    private final Vehicle vehicle;
    private final LocalDateTime entryTime;
    private final LocalDateTime exitTime;
    private final BigDecimal kwh;

    private long minutes;
    private int fractions;
    private int nightFractions;
    private long grossParking;
    private long discount;
    private long energy;

    ChargeAccount(Vehicle vehicle, LocalDateTime entryTime, LocalDateTime exitTime, BigDecimal kwh) {
        this.vehicle = vehicle;
        this.entryTime = entryTime;
        this.exitTime = exitTime;
        this.kwh = kwh;
    }

    public Vehicle vehicle() { return vehicle; }
    public LocalDateTime entryTime() { return entryTime; }
    public LocalDateTime exitTime() { return exitTime; }
    public BigDecimal kwh() { return kwh; }

    public long minutes() { return minutes; }
    public int fractions() { return fractions; }
    public int nightFractions() { return nightFractions; }
    public long grossParking() { return grossParking; }
    public long discount() { return discount; }
    public long energy() { return energy; }

    void registerParking(long minutes, int fractions, int nightCount, long grossParking) {
        this.minutes = minutes;
        this.fractions = fractions;
        this.nightFractions = nightCount;
        this.grossParking = grossParking;
    }

    void registerDiscount(long discount) { this.discount = discount; }

    void registerEnergy(long energy) { this.energy = energy; }
}
