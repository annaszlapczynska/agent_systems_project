package org.example.model;

import java.io.Serializable;

public class TransportOption implements Serializable {
    private String optionId;
    private String mode; // TRAIN or AIR
    private String provider;
    private String originCity;
    private String originCountry;
    private String destinationCity;
    private String destinationCountry;
    private String departureTime;
    private String arrivalTime;
    private int durationMin;
    private double priceEur;
    private int transfers;
    private double comfortScore;
    private boolean refundable;

    public TransportOption(String[] csvRow) {
        this.optionId = csvRow[0].trim();
        this.mode = csvRow[1].trim().toUpperCase();
        this.provider = csvRow[2].trim();
        this.originCity = csvRow[3].trim();
        this.originCountry = csvRow[4].trim();
        this.destinationCity = csvRow[5].trim();
        this.destinationCountry = csvRow[6].trim();
        this.departureTime = csvRow[7].trim();
        this.arrivalTime = csvRow[8].trim();
        this.durationMin = Integer.parseInt(csvRow[9].trim());
        this.priceEur = Double.parseDouble(csvRow[10].trim());
        this.transfers = Integer.parseInt(csvRow[11].trim());
        this.comfortScore = Double.parseDouble(csvRow[12].trim());
        this.refundable = csvRow[13].trim().equalsIgnoreCase("yes");
    }

    public String getOptionId() { return optionId; }
    public String getMode() { return mode; }
    public String getProvider() { return provider; }
    public String getOriginCity() { return originCity; }
    public String getDestinationCity() { return destinationCity; }
    public int getDurationMin() { return durationMin; }
    public double getPriceEur() { return priceEur; }
    public double getComfortScore() { return comfortScore; }

    @Override
    public String toString() {
        return String.format("%s [%s - %s] %s -> %s | Price: %.2f EUR | Duration: %d min | Transfers: %d",
                optionId, mode, provider, originCity, destinationCity, priceEur, durationMin, transfers);
    }
}