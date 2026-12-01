package org.example.model;

import java.io.Serializable;

public class AccommodationOption implements Serializable {
    private String propertyId;
    private String propertyName;
    private String city;
    private String country;
    private String region;
    private String type;
    private int stars;
    private double rating;
    private double distanceCenterKm;
    private double nightlyPriceEur;
    private boolean breakfastIncluded;
    private boolean freeCancellation;
    private boolean wifi;
    private int capacity;
    private boolean negotiationEnabled;
    private double maxDiscountPercent;

    public AccommodationOption(String[] csvRow, String region) {
        this.propertyId = csvRow[0].trim();
        this.propertyName = csvRow[1].trim();
        this.city = csvRow[2].trim();
        this.country = csvRow[3].trim();
        this.region = region;
        this.type = csvRow[4].trim();
        this.stars = Integer.parseInt(csvRow[5].trim());
        this.rating = Double.parseDouble(csvRow[6].trim());
        this.distanceCenterKm = Double.parseDouble(csvRow[7].trim());
        this.nightlyPriceEur = Double.parseDouble(csvRow[8].trim());
        this.breakfastIncluded = parseYesNo(csvRow[9]);
        this.freeCancellation = parseYesNo(csvRow[10]);
        this.wifi = parseYesNo(csvRow[11]);
        this.capacity = Integer.parseInt(csvRow[12].trim());
        this.negotiationEnabled = parseYesNo(csvRow[13]);
        this.maxDiscountPercent = csvRow.length > 14 && !csvRow[14].trim().isEmpty()
                ? Double.parseDouble(csvRow[14].trim())
                : 0.0;
    }

    private boolean parseYesNo(String value) {
        String v = value.trim().toLowerCase();
        return v.equals("yes") || v.equals("true") || v.equals("1");
    }

    public double getMinPricePerNightEur() {
        return nightlyPriceEur * (1.0 - (maxDiscountPercent / 100.0));
    }

    public String getPropertyId() { return propertyId; }
    public String getPropertyName() { return propertyName; }
    public String getCity() { return city; }
    public String getCountry() { return country; }
    public String getRegion() { return region; }
    public String getType() { return type; }
    public int getStars() { return stars; }
    public double getRating() { return rating; }
    public double getDistanceCenterKm() { return distanceCenterKm; }
    public double getNightlyPriceEur() { return nightlyPriceEur; }
    public boolean isBreakfastIncluded() { return breakfastIncluded; }
    public boolean isFreeCancellation() { return freeCancellation; }
    public boolean isWifi() { return wifi; }
    public int getCapacity() { return capacity; }
    public boolean isNegotiationEnabled() { return negotiationEnabled; }
    public double getMaxDiscountPercent() { return maxDiscountPercent; }

    public void setNightlyPriceEur(double nightlyPriceEur) {
        this.nightlyPriceEur = nightlyPriceEur;
    }

    @Override
    public String toString() {
        return String.format("%s [%s - %s] %s, %s | %.2f EUR/night | Rating: %.1f | Center: %.1f km | Cap: %d | Neg: %s (max %.0f%%)",
                propertyId, type, propertyName, city, country, nightlyPriceEur, rating, distanceCenterKm,
                capacity, negotiationEnabled, maxDiscountPercent);
    }
}