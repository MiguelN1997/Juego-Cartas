import com.cronicas.imperiales.core.*;
import java.util.*;

public class Sim {
    static void runTurn(Game g, AI me, AI opp, int side) {
        g.beginTurn(side); if (g.winner >= 0) return;
        int guard = 0; while (guard++ < 40 && me.mainStep(g, side, true)) {}
        if (g.winner >= 0) return;
        List<Ally> atk = me.chooseAttackers(g, side);
        if (!atk.isEmpty()) { g.declareAttackers(side, atk); g.resolveCombat(side, atk, opp.chooseBlocks(g, 1 - side, atk)); }
        if (g.winner >= 0) return;
        guard = 0; while (guard++ < 40 && me.mainStep(g, side, false)) {}
        g.endTurn();
    }
    /** devuelve {ganador(0/1), turnos} */
    static int[] play(int l0, int l1, boolean zeroFirst, Random r) {
        Game g = new Game(CardDB.aiDeck(l0, r), CardDB.aiDeck(l1, r), "A", "B", r);
        AI a0 = new AI(l0, r), a1 = new AI(l1, r);
        int side = zeroFirst ? 0 : 1, n = 0;
        while (g.winner < 0 && n++ < 300) { runTurn(g, side == 0 ? a0 : a1, side == 0 ? a1 : a0, side); side = 1 - side; }
        if (g.winner < 0) return new int[]{-1, n};
        return new int[]{g.winner, g.turnNo};
    }
    public static void main(String[] args) {
        System.out.println("Cartas totales: " + CardDB.ALL.size());
        Set<String> names = new HashSet<>(); for (Card c : CardDB.ALL) names.add(c.name);
        System.out.println("Nombres únicos: " + names.size());
        int[] rc = new int[5]; for (Card c : CardDB.BY_EDITION.get(0)) rc[c.rarity.ordinal()]++;
        System.out.println("Rarezas edición 0 [N,PC,R,E,L]: " + Arrays.toString(rc));
        Random r = new Random(42);
        int[] freq = new int[5]; int N = 50000;
        for (int i = 0; i < N; i++) for (Card c : CardDB.pack(r.nextInt(5), r)) freq[c.rarity.ordinal()]++;
        double tot = N * (double) CardDB.PACK_SIZE;
        System.out.printf("Frecuencia real en sobres %%: N %.2f PC %.2f R %.2f E %.2f L %.2f%n", freq[0]*100/tot, freq[1]*100/tot, freq[2]*100/tot, freq[3]*100/tot, freq[4]*100/tot);
        int G = 600;
        String[] ln = {"Fácil", "Normal", "Difícil"};
        for (int a = 0; a < 3; a++) for (int b = 0; b < 3; b++) {
            int wa = 0, draws = 0; long turns = 0;
            for (int i = 0; i < G; i++) { int[] res = play(a, b, i % 2 == 0, r); if (res[0] == 0) wa++; if (res[0] < 0) draws++; turns += res[1]; }
            System.out.printf("%-8s vs %-8s : gana A %5.1f%%  sin final %d  turnos medios %.1f%n", ln[a], ln[b], wa * 100.0 / G, draws, turns / (double) G);
        }
        // Mazo inicial del jugador vs IA
        for (int l = 0; l < 3; l++) { int w = 0; for (int i = 0; i < G; i++) {
            Game g = new Game(CardDB.starterDeck(r), CardDB.aiDeck(l, r), "J", "IA", r); AI p = new AI(1, r), ai = new AI(l, r);
            int side = i % 2, n = 0; while (g.winner < 0 && n++ < 300) { runTurn(g, side == 0 ? p : ai, side == 0 ? ai : p, side); side = 1 - side; }
            if (g.winner == 0) w++; }
            System.out.printf("Mazo inicial (IA normal) vs IA %s: gana %.1f%%%n", ln[l], w * 100.0 / G); }
    }
}
