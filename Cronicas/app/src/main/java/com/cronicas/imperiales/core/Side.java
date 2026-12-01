package com.cronicas.imperiales.core;

import java.util.ArrayList;

public final class Side {
    public final String name;
    public final ArrayList<Card> deck = new ArrayList<>(), hand = new ArrayList<>(), grave = new ArrayList<>(), totems = new ArrayList<>();
    public final ArrayList<Gold> golds = new ArrayList<>();
    public final ArrayList<Ally> allies = new ArrayList<>();
    public boolean oroPlayed;
    public Side(String n) { name = n; }
}
