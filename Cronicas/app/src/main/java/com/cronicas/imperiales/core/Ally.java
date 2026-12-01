package com.cronicas.imperiales.core;

public final class Ally {
    public final Card card; public Card weapon;
    public boolean tapped, sick; public int buff;
    public Ally(Card c, boolean sick) { card = c; this.sick = sick; }
}
