package com.cronicas.imperiales.core;

public enum Race {
    ALBA("Alba", 0xFFE0B84A), OCASO("Ocaso", 0xFF8E44AD), BOSQUE("Bosque", 0xFF3E9B4F),
    ARENA("Arena", 0xFFD9822B), TORMENTA("Tormenta", 0xFF3E7FD0), NEUTRAL("Neutral", 0xFF8A94A0);
    public final String label; public final int color;
    Race(String l, int c) { label = l; color = c; }
}
