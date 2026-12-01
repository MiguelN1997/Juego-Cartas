package com.cronicas.imperiales.core;

public final class Gold {
    public final Card card; public final int value; public boolean tapped;
    public Gold(Card c) { card = c; value = c.gold; tapped = c.entersTapped; }
}
