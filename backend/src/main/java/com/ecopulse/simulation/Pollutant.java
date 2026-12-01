package com.ecopulse.simulation;

/** Загрязняющие вещества, которые измеряют датчики АСМ на дымовой трубе. */
public enum Pollutant {
    SO2("SO₂"),
    NOX("NOx"),
    DUST("Пыль");

    private final String label;

    Pollutant(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }
}
