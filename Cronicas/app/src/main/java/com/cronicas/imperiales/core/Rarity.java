package com.cronicas.imperiales.core;

public enum Rarity {
    NORMAL("Normal", 0xFFB0B7BF), POCO_COMUN("Poco común", 0xFF4CAF50), RARA("Rara", 0xFF2F8BFF),
    EPICA("Épica", 0xFFB44CFF), LEGENDARIA("Legendaria", 0xFFFFC107);
    public final String label; public final int color;
    Rarity(String l, int c) { label = l; color = c; }
}
