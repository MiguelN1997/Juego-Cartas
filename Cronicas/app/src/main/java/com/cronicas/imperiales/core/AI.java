package com.cronicas.imperiales.core;

import java.util.*;

/** IA con 3 niveles: 0 Fácil (casi azar), 1 Normal (heurísticas), 2 Difícil (evalúa subconjuntos de ataque y bloqueos). */
public final class AI {
    public final int level;
    private final Random rnd;
    public AI(int level, Random rnd) { this.level = level; this.rnd = rnd; }

    private static final class Play { Card card; Ally target; double score; Play(Card c, Ally t, double s) { card = c; target = t; score = s; } }

    private static double castleWeight(int castle) { return 1.2 + Math.max(0, 20 - castle) * 0.2; }

    // ------------------------------------------------------------------ fase principal
    /** Realiza UNA acción. Devuelve false cuando no queda nada por hacer. pre=true antes de atacar. */
    public boolean mainStep(Game g, int me, boolean pre) {
        if (g.winner >= 0) return false;
        Side p = g.s[me];
        if (!p.oroPlayed) {
            Card oro = chooseOro(g, me);
            if (oro != null && (level > 0 || rnd.nextInt(100) < 85)) { g.play(me, oro, null); return true; }
        }
        List<Play> opts = new ArrayList<>();
        for (Card c : new ArrayList<>(p.hand)) {
            if (c.type == Type.ORO || !g.canPlay(me, c)) continue;
            Play pl = eval(g, me, c, pre);
            if (pl != null && pl.score > 0) opts.add(pl);
        }
        if (opts.isEmpty()) return false;
        Play ch;
        if (level == 0) {
            if (rnd.nextInt(100) < 25) return false;
            ch = opts.get(rnd.nextInt(opts.size()));
            if (g.needsTarget(ch.card)) { List<Ally> t = g.targets(me, ch.card); ch.target = t.get(rnd.nextInt(t.size())); }
        } else {
            ch = opts.get(0);
            for (Play o : opts) if (o.score > ch.score) ch = o;
        }
        return g.play(me, ch.card, ch.target);
    }

    private Card chooseOro(Game g, int me) {
        Side p = g.s[me]; List<Card> oros = new ArrayList<>();
        for (Card c : p.hand) if (c.type == Type.ORO) oros.add(c);
        if (oros.isEmpty()) return null;
        if (level == 0) return oros.get(rnd.nextInt(oros.size()));
        Card best = null; double bs = -1;
        int total = g.goldTotal(me);
        boolean bigInHand = false; for (Card c : p.hand) if (c.type != Type.ORO && c.cost >= 5) bigInHand = true;
        for (Card c : oros) {
            double sc = 1;
            if (c.effect == Effect.DRAW) sc = total >= 4 ? 2 : 0.5;
            if (c.effect == Effect.SELF_MILL) sc = (total >= 2 && p.deck.size() > 22 && bigInHand) ? 3 : 0.2;
            if (sc > bs) { bs = sc; best = c; }
        }
        return best;
    }

    private Play eval(Game g, int me, Card c, boolean pre) {
        Side p = g.s[me]; int opp = 1 - me; Side o = g.s[opp];
        double sc = 0; Ally t = null;
        int ready = g.readyAttackers(me).size();
        switch (c.type) {
            case ALIADO: {
                sc = 10 + c.cost * 3 + c.str + (c.haste ? 2 : 0) + (c.flying ? 3 : 0) + (c.first ? 2 : 0) + (c.siege ? 2 : 0);
                if (c.effect == Effect.DRAW) sc += 3;
                if (c.effect == Effect.DESTROY && g.bestKillTarget(opp, c.effVal) != null) sc += 6;
                if (level == 2 && o.allies.size() > p.allies.size()) sc += c.str;
                break; }
            case ARMA: {
                for (Ally a : p.allies) if (t == null || g.value(me, a) > g.value(me, t)) t = a;
                if (t == null) return null;
                sc = 8 + c.str * 2 + (c.flying ? 3 : 0) + (c.first ? 3 : 0) + (c.siege ? 2 : 0);
                if (level == 2 && t.tapped && ready > 0) sc -= 2;
                break; }
            case TOTEM: {
                int same = 0; for (Ally a : p.allies) if (a.card.race == c.race) same++;
                switch (c.effect) {
                    case AURA_RACE: sc = 3 + same * 4 * c.effVal; break;
                    case AURA_ALL: sc = 2 + p.allies.size() * 4 * c.effVal; break;
                    case TOTEM_MILL: sc = 9 + c.effVal * 2; break;
                    case TOTEM_HEAL: sc = p.deck.size() < 24 ? 8 : 2; break;
                    default: sc = 1;
                }
                break; }
            case TALISMAN: {
                switch (c.effect) {
                    case DESTROY: {
                        List<Ally> ts = g.targets(me, c);
                        for (Ally a : ts) if (t == null || g.value(opp, a) > g.value(opp, t)) t = a;
                        if (t == null) return null;
                        double v = g.value(opp, t);
                        if (level == 2 && v < c.cost * 2) return null;
                        sc = v + 4 - c.cost * 2; break; }
                    case DRAW: sc = p.hand.size() < 7 ? 9 : 2; break;
                    case MILL: sc = o.deck.size() <= c.effVal ? 1000 : 7; break;
                    case HEAL: sc = p.deck.size() <= 20 ? 7 : 0; break;
                    case PUMP_ALL: sc = (pre && ready >= 2) ? 8 : 0; break;
                    case TAP_ALL: { int ub = 0; for (Ally a : o.allies) if (!a.tapped) ub++; sc = (pre && ready >= 1 && ub >= 1) ? 5 + 3 * Math.min(ready, ub) : 0; break; }
                    case BOUNCE: {
                        for (Ally a : o.allies) if (t == null || g.value(opp, a) > g.value(opp, t)) t = a;
                        if (t == null) return null;
                        sc = g.value(opp, t) - 8; break; }
                    default: sc = 0;
                }
                break; }
            default: return null;
        }
        return new Play(c, t, sc);
    }

    // ------------------------------------------------------------------ ataque
    public List<Ally> chooseAttackers(Game g, int me) {
        List<Ally> ready = g.readyAttackers(me), res = new ArrayList<>();
        if (ready.isEmpty()) return res;
        int opp = 1 - me; Side o = g.s[opp];
        if (level == 0) {
            boolean noBlock = true; for (Ally b : o.allies) if (!b.tapped) noBlock = false;
            for (Ally a : ready) if (rnd.nextInt(100) < (noBlock ? 70 : 35)) res.add(a);
            return res;
        }
        if (level == 1) {
            for (Ally a : ready) {
                int sa = g.strength(me, a); boolean danger = false, trade = false;
                for (Ally b : g.legalBlockers(opp, a)) {
                    int r = Game.duel(sa, g.first(a), g.strength(opp, b), g.first(b));
                    if (r == 2) danger = true; else if (r == 3) trade = true;
                }
                if (!danger && (!trade || o.deck.size() <= 12)) res.add(a);
            }
            return res;
        }
        // Difícil: evalúa todos los subconjuntos (máx. 8 candidatos)
        Collections.sort(ready, (x, y) -> g.value(me, y) - g.value(me, x));
        List<Ally> cand = ready.size() > 8 ? new ArrayList<>(ready.subList(0, 8)) : ready;
        double best = 0; List<Ally> bestSet = res;
        for (int mask = 1; mask < (1 << cand.size()); mask++) {
            List<Ally> atk = new ArrayList<>();
            for (int i = 0; i < cand.size(); i++) if ((mask & (1 << i)) != 0) atk.add(cand.get(i));
            double sc = evalAttack(g, me, atk, blocks(g, opp, atk, 2));
            if (sc > best) { best = sc; bestSet = atk; }
        }
        return bestSet;
    }

    private double evalAttack(Game g, int me, List<Ally> atk, Map<Ally, Ally> bl) {
        int opp = 1 - me; double score = 0; int dmg = 0; Set<Ally> deadOpp = new HashSet<>();
        for (Ally a : atk) {
            Ally b = bl.get(a);
            if (b == null) dmg += g.castleDamage(me, a);
            else {
                int r = Game.duel(g.strength(me, a), g.first(a), g.strength(opp, b), g.first(b));
                if (r == 1 || r == 3) { score += g.value(opp, b); deadOpp.add(b); }
                if (r == 2 || r == 3) score -= g.value(me, a) * 1.1;
            }
        }
        score += dmg * castleWeight(g.s[opp].deck.size());
        if (dmg >= g.s[opp].deck.size()) score += 1000;
        int threats = 0; double risk = 0;
        for (Ally b : g.s[opp].allies) if (!deadOpp.contains(b)) { threats++; risk += g.castleDamage(opp, b); }
        int defenders = 0;
        for (Ally a : g.s[me].allies) if (!atk.contains(a) && !a.tapped) defenders++;
        double exposure = threats == 0 ? 0 : Math.max(0, threats - defenders) / (double) threats;
        return score - risk * exposure * castleWeight(g.s[me].deck.size()) * 0.8;
    }

    // ------------------------------------------------------------------ bloqueo
    public Map<Ally, Ally> chooseBlocks(Game g, int me, List<Ally> atk) { return blocks(g, me, atk, level); }

    private Map<Ally, Ally> blocks(Game g, int def, List<Ally> atk, int lvl) {
        int att = 1 - def; Map<Ally, Ally> out = new LinkedHashMap<>();
        List<Ally> avail = new ArrayList<>();
        for (Ally b : g.s[def].allies) if (!b.tapped) avail.add(b);
        if (avail.isEmpty() || atk.isEmpty()) return out;
        List<Ally> order = new ArrayList<>(atk);
        Collections.sort(order, (x, y) -> g.castleDamage(att, y) - g.castleDamage(att, x));
        int castle = g.s[def].deck.size();
        if (lvl == 0) {
            for (Ally a : order) if (rnd.nextInt(100) < 40) {
                List<Ally> l = new ArrayList<>(); for (Ally b : avail) if (g.canBlock(b, a)) l.add(b);
                if (!l.isEmpty()) { Ally b = l.get(rnd.nextInt(l.size())); out.put(a, b); avail.remove(b); }
            }
            return out;
        }
        if (lvl == 1) {
            for (Ally a : order) {
                int sa = g.strength(att, a); Ally win = null, trade = null;
                for (Ally b : avail) {
                    if (!g.canBlock(b, a)) continue;
                    int r = Game.duel(sa, g.first(a), g.strength(def, b), g.first(b));
                    if (r == 2 && (win == null || g.value(def, b) < g.value(def, win))) win = b;
                    if (r == 3 && g.value(def, b) <= g.value(att, a) && (trade == null || g.value(def, b) < g.value(def, trade))) trade = b;
                }
                Ally pick = win != null ? win : (trade != null && (castle <= 14 || true) ? trade : null);
                if (pick == null && castle <= 4) { for (Ally b : avail) if (g.canBlock(b, a) && (pick == null || g.value(def, b) < g.value(def, pick))) pick = b; }
                if (pick != null) { out.put(a, pick); avail.remove(pick); }
            }
            return out;
        }
        double w = castleWeight(castle);
        for (Ally a : order) {
            int sa = g.strength(att, a); double dmg = g.castleDamage(att, a); Ally bestB = null; double bs = 0;
            for (Ally b : avail) {
                if (!g.canBlock(b, a)) continue;
                int r = Game.duel(sa, g.first(a), g.strength(def, b), g.first(b));
                double sc = dmg * w;
                if (r == 1 || r == 3) sc -= g.value(def, b) * 1.1;
                if (r == 2 || r == 3) sc += g.value(att, a);
                if (sc > bs) { bs = sc; bestB = b; }
            }
            if (bestB != null) { out.put(a, bestB); avail.remove(bestB); }
        }
        // Supervivencia: si el daño sin bloquear es letal, bloquear lo que se pueda
        int unblocked = 0; for (Ally a : order) if (!out.containsKey(a)) unblocked += g.castleDamage(att, a);
        if (unblocked >= castle) {
            for (Ally a : order) {
                if (out.containsKey(a)) continue;
                Ally pick = null;
                for (Ally b : avail) if (g.canBlock(b, a) && (pick == null || g.value(def, b) < g.value(def, pick))) pick = b;
                if (pick != null) { out.put(a, pick); avail.remove(pick); }
            }
        }
        return out;
    }
}
