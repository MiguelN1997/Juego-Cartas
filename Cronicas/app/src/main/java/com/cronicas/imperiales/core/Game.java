package com.cronicas.imperiales.core;

import java.util.*;

/**
 * Reglas (inspiradas en los TCG de oro/aliados, propias):
 * - Castillo = mazo de 40. Pierde quien deba robar o recibir daño sin cartas en su castillo.
 * - Cada turno: despertar, robar 1 (el primer jugador no roba en su primer turno), jugar 1 Oro y cartas pagando oro, atacar una vez.
 * - Aliados recién jugados no atacan (salvo Ímpetu). Los atacantes quedan cansados y no bloquean en el turno rival.
 * - Combate: gana la mayor Fuerza; empate = mueren ambos (Primer golpe gana empates). Sin bloqueo: daño al castillo = ceil(Fuerza/2) (+1 Asedio).
 */
public final class Game {
    public static final int DECK_SIZE = 40, HAND_START = 7, HAND_MAX = 10;
    public final Side[] s = new Side[2];
    public final Random rnd;
    public int turn, turnNo, winner = -1;
    public final ArrayList<String> log = new ArrayList<>();

    public Game(List<Card> d0, List<Card> d1, String n0, String n1, Random rnd) {
        this.rnd = rnd;
        s[0] = new Side(n0); s[1] = new Side(n1);
        s[0].deck.addAll(d0); s[1].deck.addAll(d1);
        for (int i = 0; i < 2; i++) { setupHand(i); s[i].golds.add(new Gold(CardDB.BASIC_GOLD)); }
    }

    private void setupHand(int i) {
        Side p = s[i];
        for (int tries = 0; tries < 8; tries++) {
            p.deck.addAll(p.hand); p.hand.clear();
            Collections.shuffle(p.deck, rnd);
            for (int k = 0; k < HAND_START && !p.deck.isEmpty(); k++) p.hand.add(p.deck.remove(0));
            int g = 0; for (Card c : p.hand) if (c.type == Type.ORO) g++;
            if (g >= 2 && g <= 5) break;
        }
    }

    public void log(String m) { log.add(m); if (log.size() > 80) log.remove(0); }

    // ---------------------------------------------------------------- turnos
    public void beginTurn(int side) {
        turn = side; turnNo++;
        Side p = s[side];
        for (Gold g : p.golds) g.tapped = false;
        for (Ally a : p.allies) { a.tapped = false; a.sick = false; }
        p.oroPlayed = false;
        log("Turno " + turnNo + ": " + p.name);
        if (turnNo > 1) draw(side, 1);
        if (winner >= 0) return;
        for (Card t : new ArrayList<>(p.totems)) {
            if (t.effect == Effect.TOTEM_MILL) damage(1 - side, t.effVal);
            else if (t.effect == Effect.TOTEM_HEAL) heal(side, t.effVal);
        }
    }

    public void endTurn() { for (int i = 0; i < 2; i++) for (Ally a : s[i].allies) a.buff = 0; }

    public void lose(int side) { if (winner < 0) { winner = 1 - side; log(s[side].name + " se queda sin castillo."); } }

    public void draw(int side, int n) {
        Side p = s[side];
        for (int i = 0; i < n; i++) {
            if (p.deck.isEmpty()) { lose(side); return; }
            Card c = p.deck.remove(0);
            if (p.hand.size() >= HAND_MAX) p.grave.add(c); else p.hand.add(c);
        }
    }

    public void damage(int side, int n) {
        Side p = s[side];
        for (int i = 0; i < n; i++) {
            if (p.deck.isEmpty()) break;
            p.grave.add(p.deck.remove(0));
        }
        if (p.deck.isEmpty()) lose(side);
    }

    public void heal(int side, int n) {
        Side p = s[side];
        for (int i = 0; i < n && !p.grave.isEmpty(); i++) p.deck.add(p.grave.remove(rnd.nextInt(p.grave.size())));
    }

    // ---------------------------------------------------------------- consultas
    public int goldAvail(int side) { int v = 0; for (Gold g : s[side].golds) if (!g.tapped) v += g.value; return v; }
    public int goldTotal(int side) { int v = 0; for (Gold g : s[side].golds) v += g.value; return v; }

    public int strength(int side, Ally a) {
        int v = a.card.str + (a.weapon != null ? a.weapon.str : 0) + a.buff;
        for (Card t : s[side].totems) {
            if (t.effect == Effect.AURA_ALL) v += t.effVal;
            else if (t.effect == Effect.AURA_RACE && a.card.race == t.race) v += t.effVal;
        }
        return Math.max(0, v);
    }
    public boolean flying(Ally a) { return a.card.flying || (a.weapon != null && a.weapon.flying); }
    public boolean first(Ally a) { return a.card.first || (a.weapon != null && a.weapon.first); }
    public boolean siege(Ally a) { return a.card.siege || (a.weapon != null && a.weapon.siege); }
    public int value(int side, Ally a) {
        int v = strength(side, a) * 3 + a.card.cost;
        if (flying(a)) v += 3; if (first(a)) v += 2; if (siege(a)) v += 2;
        if (a.weapon != null) v += a.weapon.cost;
        return v;
    }

    public boolean needsTarget(Card c) {
        return c.type == Type.ARMA || (c.type == Type.TALISMAN && (c.effect == Effect.DESTROY || c.effect == Effect.BOUNCE));
    }

    /** Objetivos válidos para jugar la carta (propios para armas, rivales para destruir/devolver). */
    public List<Ally> targets(int side, Card c) {
        List<Ally> out = new ArrayList<>();
        if (c.type == Type.ARMA) out.addAll(s[side].allies);
        else if (c.type == Type.TALISMAN && c.effect == Effect.DESTROY) { for (Ally a : s[1 - side].allies) if (strength(1 - side, a) <= c.effVal) out.add(a); }
        else if (c.type == Type.TALISMAN && c.effect == Effect.BOUNCE) out.addAll(s[1 - side].allies);
        return out;
    }

    public boolean canPlay(int side, Card c) {
        if (winner >= 0) return false;
        if (c.type == Type.ORO) return !s[side].oroPlayed;
        if (c.cost > goldAvail(side)) return false;
        if (needsTarget(c)) return !targets(side, c).isEmpty();
        return true;
    }

    // ---------------------------------------------------------------- jugar cartas
    private void payGold(int side, int cost) {
        List<Gold> av = new ArrayList<>();
        for (Gold g : s[side].golds) if (!g.tapped) av.add(g);
        Collections.sort(av, new Comparator<Gold>() { public int compare(Gold a, Gold b) { return a.value - b.value; } });
        int need = cost;
        for (Gold g : av) { if (need <= 0) break; g.tapped = true; need -= g.value; }
    }

    public boolean play(int side, Card c, Ally target) {
        if (!canPlay(side, c)) return false;
        if (needsTarget(c) && (target == null || !targets(side, c).contains(target))) return false;
        Side p = s[side];
        if (c.type != Type.ORO) payGold(side, c.cost);
        p.hand.remove(c);
        switch (c.type) {
            case ALIADO: p.allies.add(new Ally(c, !c.haste)); log(p.name + " juega " + c.name); apply(side, c, null); break;
            case ARMA: if (target.weapon != null) p.grave.add(target.weapon); target.weapon = c; log(p.name + " equipa " + c.name); break;
            case TOTEM: p.totems.add(c); log(p.name + " juega " + c.name); break;
            case TALISMAN: log(p.name + " usa " + c.name); apply(side, c, target); p.grave.add(c); break;
            case ORO: p.golds.add(new Gold(c)); p.oroPlayed = true; apply(side, c, null); break;
        }
        return true;
    }

    public Ally bestKillTarget(int side, int maxStr) {
        Ally best = null;
        for (Ally a : s[side].allies) if (strength(side, a) <= maxStr && (best == null || value(side, a) > value(side, best))) best = a;
        return best;
    }

    private void apply(int side, Card c, Ally target) {
        int opp = 1 - side;
        switch (c.effect) {
            case DRAW: draw(side, c.effVal); break;
            case MILL: damage(opp, c.effVal); break;
            case HEAL: heal(side, c.effVal); break;
            case DESTROY: { Ally t = target != null ? target : bestKillTarget(opp, c.effVal); if (t != null) kill(opp, t); break; }
            case PUMP_ALL: for (Ally a : s[side].allies) a.buff += c.effVal; break;
            case TAP_ALL: for (Ally a : s[opp].allies) a.tapped = true; break;
            case BOUNCE: if (target != null) { s[opp].allies.remove(target); s[opp].hand.add(target.card); if (target.weapon != null) s[opp].grave.add(target.weapon); } break;
            case SELF_MILL: damage(side, c.effVal); break;
            default: break;
        }
    }

    public void kill(int side, Ally a) {
        if (!s[side].allies.remove(a)) return;
        s[side].grave.add(a.card);
        if (a.weapon != null) s[side].grave.add(a.weapon);
        log(a.card.name + " cae.");
    }

    // ---------------------------------------------------------------- combate
    public boolean canAttack(Ally a) { return winner < 0 && !a.tapped && !a.sick; }
    public List<Ally> readyAttackers(int side) { List<Ally> r = new ArrayList<>(); for (Ally a : s[side].allies) if (canAttack(a)) r.add(a); return r; }
    public boolean canBlock(Ally b, Ally attacker) { return !b.tapped && (!flying(attacker) || flying(b)); }
    public List<Ally> legalBlockers(int defSide, Ally attacker) { List<Ally> r = new ArrayList<>(); for (Ally b : s[defSide].allies) if (canBlock(b, attacker)) r.add(b); return r; }
    public boolean anyBlockPossible(int defSide, List<Ally> atk) { for (Ally a : atk) if (!legalBlockers(defSide, a).isEmpty()) return true; return false; }
    public int castleDamage(int side, Ally a) { return Math.max(1, (strength(side, a) + 1) / 2) + (siege(a) ? 1 : 0); }

    /** 1 = atacante gana, 2 = bloqueador gana, 3 = mueren ambos. */
    public static int duel(int sa, boolean fa, int sb, boolean fb) {
        if (sa > sb) return 1; if (sa < sb) return 2;
        if (fa && !fb) return 1; if (fb && !fa) return 2;
        return 3;
    }

    public void declareAttackers(int side, List<Ally> atk) {
        for (Ally a : atk) a.tapped = true;
        if (!atk.isEmpty()) log(s[side].name + " ataca con " + atk.size() + (atk.size() == 1 ? " aliado." : " aliados."));
    }

    public void resolveCombat(int atkSide, List<Ally> atk, Map<Ally, Ally> blocks) {
        int def = 1 - atkSide;
        Set<Ally> usedBlockers = new HashSet<>();
        for (Ally a : atk) {
            if (winner >= 0) return;
            if (!s[atkSide].allies.contains(a)) continue;
            Ally b = blocks == null ? null : blocks.get(a);
            if (b != null && (!s[def].allies.contains(b) || usedBlockers.contains(b) || !canBlock(b, a))) b = null;
            if (b == null) { int d = castleDamage(atkSide, a); log(a.card.name + " golpea el castillo (" + d + ")."); damage(def, d); }
            else {
                usedBlockers.add(b);
                int r = duel(strength(atkSide, a), first(a), strength(def, b), first(b));
                log(a.card.name + " vs " + b.card.name);
                if (r == 1 || r == 3) kill(def, b);
                if (r == 2 || r == 3) kill(atkSide, a);
            }
        }
    }
}
