package com.cronicas.imperiales.core;

public final class Card {
    public String id, name, text;
    public int edition, number;
    public Race race = Race.NEUTRAL;
    public Type type = Type.ALIADO;
    public Rarity rarity = Rarity.NORMAL;
    public int cost, str, gold = 1;
    public Effect effect = Effect.NONE;
    public int effVal;
    public boolean haste, flying, first, siege, entersTapped;

    public String editionName() { return edition < 0 ? "Básica" : CardDB.EDITION_NAMES[edition]; }
}
