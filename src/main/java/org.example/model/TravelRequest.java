package org.example.model;

import java.io.Serializable;

public class TravelRequest implements Serializable {
    private String requestId;
    private String origin;
    private String destination;
    private double maxTransportEur;
    private double maxHotelPerNightEur;
    private int nights;
    private String preferredMode; // TRAIN, AIR, or ANY
    private int maxTransportDurationMin;
    private double minHotelRating;
    private double maxCenterDistanceKm;
    private boolean negotiationEnabled;

    public TravelRequest(String requestId, String origin, String destination,
                         double maxTransportEur, double maxHotelPerNightEur, int nights,
                         String preferredMode, int maxTransportDurationMin,
                         double minHotelRating, double maxCenterDistanceKm, boolean negotiationEnabled) {
        this.requestId = requestId;
        this.origin = origin;
        this.destination = destination;
        this.maxTransportEur = maxTransportEur;
        this.maxHotelPerNightEur = maxHotelPerNightEur;
        this.nights = nights;
        this.preferredMode = preferredMode.toUpperCase();
        this.maxTransportDurationMin = maxTransportDurationMin;
        this.minHotelRating = minHotelRating;
        this.maxCenterDistanceKm = maxCenterDistanceKm;
        this.negotiationEnabled = negotiationEnabled;
    }

    public String getRequestId() { return requestId; }
    public String getOrigin() { return origin; }
    public String getDestination() { return destination; }
    public double getMaxTransportEur() { return maxTransportEur; }
    public String getPreferredMode() { return preferredMode; }
    public int getMaxTransportDurationMin() { return maxTransportDurationMin; }

    public double getMaxHotelPerNightEur() { return maxHotelPerNightEur; }
    public int getNights() { return nights; }
    public double getMinHotelRating() { return minHotelRating; }
    public double getMaxCenterDistanceKm() { return maxCenterDistanceKm; }
    public boolean isNegotiationEnabled() { return negotiationEnabled; }
}