package co.edu.upc.parking.services;

import co.edu.upc.parking.entities.Vehicle;
import java.time.Duration;
import java.time.LocalDateTime;

/**
 * Parking by 15-minute fractions: 10 free minutes (if exceeded, everything is charged from the entry),
 * +20 % on fractions that start between 10:00 p.m. and 5:59 a.m., and a maximum for each window
 * of 24 hours counted from the entry time. Everything in whole pesos (no decimals).
 */
public class FractionParkingRule implements ChargeRule {

    static final int FREE_MINUTES = 10;
    static final int FRACTION_MINUTES = 15;
    static final int WINDOW_MINUTES = 24 * 60;

    @Override
    public void apply(ChargeAccount account) {
        long minutes = Duration.between(account.entryTime(), account.exitTime()).toMinutes();
        if (minutes <= FREE_MINUTES) {
            account.registerParking(minutes, 0, 0, 0);
            return;
        }
        Vehicle v = account.vehicle();
        int fractions = (int) ((minutes + FRACTION_MINUTES - 1) / FRACTION_MINUTES);
        int nightCount = 0;
        long total = 0;
        long windowTotal = 0;
        long currentWindow = 0;
        for (int i = 0; i < fractions; i++) {
            long offset = (long) i * FRACTION_MINUTES;
            long window = offset / WINDOW_MINUTES;
            if (window != currentWindow) {
                total += Math.min(windowTotal, v.maximumPer24Hours());
                windowTotal = 0;
                currentWindow = window;
            }
            if (isNight(account.entryTime().plusMinutes(offset))) {
                nightCount++;
                windowTotal += v.fractionRate() * 120L / 100;
            } else {
                windowTotal += v.fractionRate();
            }
        }
        total += Math.min(windowTotal, v.maximumPer24Hours());
        account.registerParking(minutes, fractions, nightCount, total);
    }

    /** Between 22:00 and 05:59 (inclusive). */
    static boolean isNight(LocalDateTime fractionStart) {
        int time = fractionStart.getHour();
        return time >= 22 || time < 6;
    }
}
