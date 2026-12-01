package com.cronicas.imperiales.core;

import java.util.*;

/** Catálogo ORIGINAL generado proceduralmente (5 ediciones x 80 cartas + Oro Básico). Determinista: mismas cartas siempre. */
public final class CardDB {
    private CardDB() {}
    public static final int EDITIONS = 5, PACK_SIZE = 11;
    public static final String[] EDITION_NAMES = {"Albor y Ocaso", "Furia de Tormenta", "Arenas Eternas", "Bosque Ancestral", "Crisol de Titanes"};
    public static final String[] EDITION_BLURBS = {
        "Luz contra sombra: huestes del Alba y legiones del Ocaso.",
        "Rayos, hielo y bestias furiosas del norte.",
        "Faraones, hechiceros y secretos bajo las dunas.",
        "Guardianes ancestrales y la sabiduría del bosque.",
        "Gigantes de tormenta y colosos de arena en guerra."};
    /** Probabilidades (%) por carta: Normal, Poco común, Rara, Épica, Legendaria. */
    public static final double[] ODDS = {62, 25, 9.5, 3, 0.5};
    /** Probabilidades de la última carta del sobre (Rara o mejor garantizada). */
    public static final double[] ODDS_LAST = {0, 0, 80, 17, 3};

    public static final List<Card> ALL = new ArrayList<>();
    public static final Map<String, Card> BY_ID = new HashMap<>();
    public static final List<List<Card>> BY_EDITION = new ArrayList<>();
    public static final Card BASIC_GOLD = new Card();
    private static final List<List<List<Card>>> BY_ED_RAR = new ArrayList<>();

    private static final Race[][] ED_RACES = {
        {Race.ALBA, Race.OCASO}, {Race.TORMENTA, Race.BOSQUE}, {Race.ARENA, Race.OCASO},
        {Race.BOSQUE, Race.ALBA}, {Race.TORMENTA, Race.ARENA}};

    private static final String[][] STEMS = {
        {"Aurelio","Seraphiel","Lucía","Gabrielo","Alondra","Solmar","Eliora","Rafaela","Tiberio","Calíope","Auriel","Celeste","Orión","Valeria","Uriela","Elmira","Baldovino","Selene","Hiperia","Amaranta","Corvino","Marcela","Lucero","Aldara","Isolda","Galeno","Fabiola","Norberta","Evangelo","Clarisa"},
        {"Mordrak","Vexaria","Azmodel","Nyxara","Belphor","Kraeloth","Malvira","Zurgath","Lilithia","Morvain","Ashara","Drazhul","Xanthe","Gorvak","Illyria","Thanox","Vorag","Umbra","Sablevor","Nekrion","Hexara","Dolmar","Ygrena","Skarn","Ozmara","Velkor","Tzarin","Malkior"},
        {"Brannoc","Ysmena","Cernuno","Maelis","Robledo","Alisio","Brezal","Niamhe","Fionela","Carvallo","Zarzal","Garrazul","Colmillo","Zarpa","Rugido","Helecha","Musgo","Raíz","Lobuno","Ciervano","Tejón","Avellano","Hayedo","Aralia","Espino","Corzo"},
        {"Anhotep","Nefertar","Sekhmar","Ramsen","Hatsheb","Kebekhet","Amunra","Seshen","Tutmar","Isenet","Menkaru","Djeser","Baraka","Zahir","Khalen","Nubet","Osirin","Setekh","Thotmen","Ankhara","Bastet","Kheper","Meretu","Haruk"},
        {"Thorgrim","Ymirek","Valdis","Hrungar","Sigrun","Brynja","Eldrun","Gudrik","Hallveig","Ragnveig","Orlaf","Vidarr","Skaldi","Torvik","Helga","Bjornar","Freydis","Gunnvar","Ulfrik","Svanhild","Dagmar","Ingvar","Halvard","Solveig"}};
    private static final String[][] EPITHETS = {
        {"el Radiante","la Vigía","del Alba","Portaestandarte","el Centinela","de la Llama Blanca","el Justo","Guardiana del Umbral","el Heraldo","de Alas Doradas","el Paladín","la Misericordiosa","Custodio del Cenit","el Incorruptible","Voz del Cielo","la Consoladora","Abanderado","de la Aurora","el Penitente","la Luminosa","Capitán del Alba","la Inquebrantable"},
        {"el Devastador","de la Ceniza","Señor del Abismo","la Susurrante","el Profanador","del Crepúsculo","el Insaciable","Heraldo del Fin","la Desgarradora","el Apóstata","de las Sombras","Cazador de Almas","la Plaga","el Corrupto","Verdugo Eterno","del Pacto Roto","la Siniestra","el Caído","Portador de Ruina","de Ojos Rojos","el Embaucador","Reina del Ocaso"},
        {"el Salvaje","de la Espesura","Guardián del Claro","la Cazadora","el Ancestral","de las Raíces","Señor de la Manada","la Silvestre","el Rugiente","del Musgo Viejo","Rey del Bosque","la Sanadora","el Errante","de Garras Verdes","Protector del Roble","la Veloz","el Cornudo","de la Luna Verde","Hermano Lobo","la Centinela Verde"},
        {"el Eterno","del Desierto","Señor de las Dunas","la Sacerdotisa","el Embalsamado","de la Pirámide","Guardián de la Tumba","el Escarabajo","la Hechicera","del Sol Poniente","Faraón Olvidado","el Escriba","de Ámbar","la Esfinge","Portador del Ankh","del Nilo Seco","el Centinela de Arena","la Reina Dorada","el Cegador","de las Mil Dunas"},
        {"Rompetormentas","del Fiordo","el Berserker","Hija del Trueno","el Titán","de Escarcha","Señor del Rayo","la Valkiria","el Rúnico","de la Ventisca","Portador del Martillo","la Tempestuosa","el Gigante","de Hielo Eterno","Jarl del Norte","el Implacable","la Lanzatruenos","de la Marea Negra","el Coloso","Forjador de Tormentas"}};
    private static final String[][] THEMES = {
        {"de la Aurora","Celestial","de la Gracia","del Cenit"}, {"del Abismo","de Ceniza","del Crepúsculo","Sangriento"},
        {"del Bosque","de la Raíz","Salvaje","del Alba Verde"}, {"de las Dunas","del Desierto","de Ámbar","del Sol Ardiente"},
        {"del Trueno","del Fiordo","de Escarcha","Rúnico"}, {"Antiguo","Arcano","Olvidado","Misterioso"}};
    private static final String[] WEAPONS = {"Espada","Lanza","Hacha","Martillo","Arco","Daga","Maza","Báculo","Guadaña","Cimitarra","Alabarda","Tridente","Látigo","Hoz"};
    private static final String[] TOTEMS = {"Tótem","Monolito","Estela","Obelisco","Pilar","Ara"};
    private static final String[] ORO_NAMES = {"Oro de la Veta","Oro del Tributo","Oro de la Ofrenda","Oro del Filón","Oro del Tesoro","Oro de la Reserva","Oro Pulido","Oro Bruto"};
    private static final String[] N_DESTROY = {"Rayo","Sentencia","Ejecución","Lanza de Luz","Garra","Maldición"};
    private static final String[] N_DRAW = {"Visión","Presagio","Revelación","Oráculo","Profecía"};
    private static final String[] N_HEAL = {"Plegaria","Renacer","Bendición","Reposo"};
    private static final String[] N_MILL = {"Ruina","Plaga","Asedio Sombrío","Erosión"};
    private static final String[] N_PUMP = {"Furia","Grito de Guerra","Estandarte","Fervor"};
    private static final String[] N_TAP = {"Parálisis","Niebla","Ventisca","Letargo"};
    private static final String[] N_BOUNCE = {"Destierro","Reflujo","Llamada","Eco"};
    private static final String[] ROMAN = {"", "", "II", "III", "IV", "V", "VI", "VII", "VIII"};

    static { build(); }

    private static String unique(String n, Set<String> used) {
        String base = n; int k = 2;
        while (!used.add(n)) { n = base + " " + ROMAN[Math.min(k++, ROMAN.length - 1)]; }
        return n;
    }
    private static <T> T pick(T[] a, Random r) { return a[r.nextInt(a.length)]; }

    private static Card base(int e, int num, Type t, Rarity ra) {
        Card c = new Card();
        c.edition = e; c.number = num; c.type = t; c.rarity = ra;
        c.id = "e" + e + "-" + (num < 10 ? "0" : "") + num;
        return c;
    }

    private static Race pickRace(int e, Random r, boolean neutral) {
        int x = r.nextInt(100); Race[] er = ED_RACES[e];
        if (neutral && x >= 85) return Race.NEUTRAL;
        if (x < 38) return er[0];
        if (x < 76) return er[1];
        Race p;
        do { p = Race.values()[r.nextInt(5)]; } while (p == er[0] || p == er[1]);
        return p;
    }

    private static void build() {
        Card b = BASIC_GOLD;
        b.id = "oro-basico"; b.name = "Oro Básico"; b.edition = -1; b.number = 0; b.type = Type.ORO; b.rarity = Rarity.NORMAL;
        b.race = Race.NEUTRAL; b.cost = 0; b.gold = 1; b.text = "Produce 1 de oro.";
        ALL.add(b); BY_ID.put(b.id, b);
        Set<String> used = new HashSet<>(); used.add(b.name);
        Rarity[] R = Rarity.values();
        for (int e = 0; e < EDITIONS; e++) {
            Random r = new Random(7000 + e * 131);
            List<Card> ed = new ArrayList<>(); int num = 1;
            int[] allyN = {18, 12, 8, 4, 2}, armN = {3, 3, 1, 1, 0};
            for (int i = 0; i < 5; i++) for (int k = 0; k < allyN[i]; k++) ed.add(ally(e, num++, R[i], r, used));
            for (int i = 0; i < 5; i++) for (int k = 0; k < armN[i]; k++) ed.add(arm(e, num++, R[i], r, used));
            // Tótems: {rareza, efecto, valor, coste}
            Object[][] tot = {{Rarity.NORMAL, Effect.AURA_RACE, 1, 2}, {Rarity.POCO_COMUN, Effect.TOTEM_HEAL, 1, 3},
                {Rarity.RARA, Effect.AURA_ALL, 1, 4}, {Rarity.RARA, Effect.TOTEM_MILL, 1, 3},
                {Rarity.EPICA, Effect.AURA_RACE, 2, 4}, {Rarity.LEGENDARIA, Effect.TOTEM_MILL, 2, 5}};
            for (Object[] t : tot) ed.add(totem(e, num++, (Rarity) t[0], (Effect) t[1], (Integer) t[2], (Integer) t[3], r, used));
            // Talismanes: {rareza, efecto, valor, coste}
            Object[][] tal = {
                {Rarity.NORMAL, Effect.DRAW, 1, 1}, {Rarity.NORMAL, Effect.MILL, 3, 2}, {Rarity.NORMAL, Effect.HEAL, 3, 2},
                {Rarity.NORMAL, Effect.DESTROY, 2, 2}, {Rarity.NORMAL, Effect.PUMP_ALL, 1, 2},
                {Rarity.POCO_COMUN, Effect.DESTROY, 3, 3}, {Rarity.POCO_COMUN, Effect.DRAW, 2, 3},
                {Rarity.POCO_COMUN, Effect.TAP_ALL, 0, 3}, {Rarity.POCO_COMUN, Effect.MILL, 5, 4},
                {Rarity.RARA, Effect.DESTROY, 5, 4}, {Rarity.RARA, Effect.PUMP_ALL, 2, 3}, {Rarity.RARA, Effect.BOUNCE, 0, 2},
                {Rarity.EPICA, Effect.DESTROY, 9, 5}, {Rarity.EPICA, Effect.HEAL, 8, 5}};
            for (Object[] t : tal) ed.add(talisman(e, num++, (Rarity) t[0], (Effect) t[1], (Integer) t[2], (Integer) t[3], r, used));
            // Oros: 4 normales, 2 poco comunes (roban), 2 raras (doble oro)
            for (int k = 0; k < 8; k++) ed.add(oro(e, num++, k < 4 ? Rarity.NORMAL : k < 6 ? Rarity.POCO_COMUN : Rarity.RARA, k, r, used));
            for (Card c : ed) { ALL.add(c); BY_ID.put(c.id, c); }
            BY_EDITION.add(ed);
            List<List<Card>> byRar = new ArrayList<>();
            for (int i = 0; i < 5; i++) byRar.add(new ArrayList<>());
            for (Card c : ed) byRar.get(c.rarity.ordinal()).add(c);
            BY_ED_RAR.add(byRar);
        }
    }

    private static Card ally(int e, int num, Rarity ra, Random r, Set<String> used) {
        Card c = base(e, num, Type.ALIADO, ra);
        c.race = pickRace(e, r, false);
        int[][] cr = {{1, 3}, {2, 4}, {3, 5}, {4, 6}, {5, 7}};
        c.cost = cr[ra.ordinal()][0] + r.nextInt(cr[ra.ordinal()][1] - cr[ra.ordinal()][0] + 1);
        int ab = new int[]{0, 1, 1, 2, 3}[ra.ordinal()];
        if (ra == Rarity.NORMAL) ab = r.nextInt(4) == 0 ? 1 : 0;
        if (ra == Rarity.RARA && r.nextInt(3) == 0) ab = 2;
        List<Integer> pool = new ArrayList<>(Arrays.asList(0, 1, 2, 3, 4, 5, 6, 7));
        Collections.shuffle(pool, r);
        boolean etb = false; int n = 0;
        for (int k : pool) {
            if (n >= ab) break;
            if (k >= 4) {
                if (etb || (k == 7 && ra.ordinal() < 3)) continue;
                etb = true;
                if (k == 4) { c.effect = Effect.DRAW; c.effVal = 1; }
                if (k == 5) { c.effect = Effect.MILL; c.effVal = ra == Rarity.LEGENDARIA ? 3 : 2; }
                if (k == 6) { c.effect = Effect.HEAL; c.effVal = 2; }
                if (k == 7) { c.effect = Effect.DESTROY; c.effVal = ra == Rarity.LEGENDARIA ? 3 : 2; }
            } else if (k == 0) c.haste = true; else if (k == 1) c.flying = true; else if (k == 2) c.first = true; else c.siege = true;
            n++;
        }
        int bonus = new int[]{0, 0, 1, 1, 2}[ra.ordinal()];
        c.str = Math.max(1, c.cost + 1 + bonus - n);
        String nm;
        do { nm = pick(STEMS[c.race.ordinal()], r) + ", " + pick(EPITHETS[c.race.ordinal()], r); } while (used.contains(nm));
        c.name = unique(nm, used);
        c.text = describe(c);
        return c;
    }

    private static Card arm(int e, int num, Rarity ra, Random r, Set<String> used) {
        Card c = base(e, num, Type.ARMA, ra);
        c.race = pickRace(e, r, true);
        c.cost = ra == Rarity.NORMAL ? 1 + r.nextInt(2) : ra == Rarity.POCO_COMUN ? 2 + r.nextInt(2) : ra == Rarity.RARA ? 3 : 4;
        c.str = c.cost + (ra.ordinal() >= 3 ? 2 : 1);
        if (ra == Rarity.RARA) { if (r.nextBoolean()) c.first = true; else c.flying = true; }
        if (ra == Rarity.EPICA) { c.first = true; if (r.nextBoolean()) c.flying = true; else c.siege = true; }
        c.name = unique(pick(WEAPONS, r) + " " + pick(THEMES[c.race.ordinal()], r), used);
        c.text = describe(c);
        return c;
    }

    private static Card totem(int e, int num, Rarity ra, Effect ef, int v, int cost, Random r, Set<String> used) {
        Card c = base(e, num, Type.TOTEM, ra);
        c.race = ef == Effect.AURA_RACE ? Race.values()[r.nextInt(5)] : pickRace(e, r, true);
        c.effect = ef; c.effVal = v; c.cost = cost;
        c.name = unique(pick(TOTEMS, r) + " " + pick(THEMES[c.race.ordinal()], r), used);
        c.text = describe(c);
        return c;
    }

    private static Card talisman(int e, int num, Rarity ra, Effect ef, int v, int cost, Random r, Set<String> used) {
        Card c = base(e, num, Type.TALISMAN, ra);
        c.race = pickRace(e, r, true);
        c.effect = ef; c.effVal = v; c.cost = cost;
        String[] names = ef == Effect.DESTROY ? N_DESTROY : ef == Effect.DRAW ? N_DRAW : ef == Effect.HEAL ? N_HEAL : ef == Effect.MILL ? N_MILL
            : ef == Effect.PUMP_ALL ? N_PUMP : ef == Effect.TAP_ALL ? N_TAP : N_BOUNCE;
        c.name = unique(pick(names, r) + " " + pick(THEMES[c.race.ordinal()], r), used);
        c.text = describe(c);
        return c;
    }

    private static Card oro(int e, int num, Rarity ra, int k, Random r, Set<String> used) {
        Card c = base(e, num, Type.ORO, ra);
        c.race = pickRace(e, r, true); c.cost = 0;
        if (ra == Rarity.POCO_COMUN) { c.effect = Effect.DRAW; c.effVal = 1; c.entersTapped = true; }
        if (ra == Rarity.RARA) { c.gold = 2; c.effect = Effect.SELF_MILL; c.effVal = 2; }
        c.name = unique(ORO_NAMES[k] + (c.race == Race.NEUTRAL ? "" : " " + c.race.label), used);
        c.text = describe(c);
        return c;
    }

    private static String cartas(int n) { return n + (n == 1 ? " carta" : " cartas"); }

    private static String effectText(Card c, boolean etb) {
        String pre = etb ? "Al entrar: " : "";
        switch (c.effect) {
            case DRAW: return pre + "roba " + cartas(c.effVal) + ".";
            case MILL: return pre + "el castillo rival pierde " + cartas(c.effVal) + ".";
            case HEAL: return pre + "recupera " + cartas(c.effVal) + " del cementerio al castillo.";
            case DESTROY: return etb ? "Al entrar: destruye un aliado rival de Fuerza " + c.effVal + " o menos." : "Destruye un aliado rival de Fuerza " + c.effVal + " o menos.";
            case PUMP_ALL: return "Tus aliados ganan +" + c.effVal + " de Fuerza este turno.";
            case TAP_ALL: return "Todos los aliados rivales quedan cansados.";
            case BOUNCE: return "Devuelve un aliado rival a la mano de su dueño.";
            case SELF_MILL: return pre + "tu castillo pierde " + cartas(c.effVal) + ".";
            case AURA_RACE: return "Tus aliados de " + c.race.label + " tienen +" + c.effVal + " de Fuerza.";
            case AURA_ALL: return "Tus aliados tienen +" + c.effVal + " de Fuerza.";
            case TOTEM_MILL: return "Al inicio de tu turno: el castillo rival pierde " + cartas(c.effVal) + ".";
            case TOTEM_HEAL: return "Al inicio de tu turno: recupera " + cartas(c.effVal) + " del cementerio.";
            default: return "";
        }
    }

    private static String keywords(Card c) {
        StringBuilder sb = new StringBuilder();
        if (c.haste) sb.append("Ímpetu. "); if (c.flying) sb.append("Vuelo. ");
        if (c.first) sb.append("Primer golpe. "); if (c.siege) sb.append("Asedio. ");
        return sb.toString().trim();
    }

    public static String describe(Card c) {
        String k = keywords(c); StringBuilder sb = new StringBuilder();
        switch (c.type) {
            case ALIADO: if (!k.isEmpty()) sb.append(k); if (c.effect != Effect.NONE) { if (sb.length() > 0) sb.append("\n"); sb.append(effectText(c, true)); }
                if (sb.length() == 0) sb.append("Aliado sin habilidades."); break;
            case ARMA: sb.append("Equipa a un aliado: +").append(c.str).append(" de Fuerza."); if (!k.isEmpty()) sb.append("\nOtorga: ").append(k); break;
            case TALISMAN: sb.append(effectText(c, false)); break;
            case TOTEM: sb.append("En juego: ").append(effectText(c, false)); break;
            case ORO:
                sb.append("Produce ").append(c.gold).append(" de oro.");
                if (c.entersTapped) sb.append("\nEntra cansado.");
                if (c.effect != Effect.NONE) sb.append("\n").append(effectText(c, true));
                break;
        }
        return sb.toString();
    }

    // ------------------------------------------------------------ sobres
    private static Rarity roll(double[] odds, Random r) {
        double x = r.nextDouble() * 100, acc = 0;
        for (int i = 0; i < 5; i++) { acc += odds[i]; if (x < acc && odds[i] > 0) return Rarity.values()[i]; }
        for (int i = 4; i >= 0; i--) if (odds[i] > 0) return Rarity.values()[i];
        return Rarity.NORMAL;
    }

    /** Un sobre de la edición indicada: 11 cartas, ordenadas de menor a mayor rareza. La última es Rara o mejor. */
    public static List<Card> pack(int edition, Random r) {
        List<Card> out = new ArrayList<>();
        for (int i = 0; i < PACK_SIZE; i++) {
            Rarity ra = roll(i == PACK_SIZE - 1 ? ODDS_LAST : ODDS, r);
            List<Card> l = BY_ED_RAR.get(edition).get(ra.ordinal());
            out.add(l.get(r.nextInt(l.size())));
        }
        Collections.sort(out, new Comparator<Card>() { public int compare(Card a, Card b) { return a.rarity.ordinal() - b.rarity.ordinal(); } });
        return out;
    }

    // ------------------------------------------------------------ mazos
    private static void fill(List<Card> deck, List<Card> pool, int n, int[] w, Random r) {
        int guard = 0;
        while (n > 0 && guard++ < 5000) {
            int tot = 0; for (Card c : pool) tot += w[c.rarity.ordinal()];
            if (tot <= 0) return;
            int x = r.nextInt(tot); Card pick = pool.get(0);
            for (Card c : pool) { x -= w[c.rarity.ordinal()]; if (x < 0) { pick = c; break; } }
            int copies = 0; for (Card c : deck) if (c == pick) copies++;
            if (copies >= 3) continue;
            deck.add(pick); n--;
        }
    }

    /** Mazo de 40 al azar: 16 Oros Básicos + 24 cartas (17 aliados). */
    public static List<Card> starterDeck(Random r) {
        List<Card> d = new ArrayList<>();
        for (int i = 0; i < 16; i++) d.add(BASIC_GOLD);
        List<Card> al = new ArrayList<>(), ot = new ArrayList<>();
        for (Card c : ALL) { if (c.type == Type.ALIADO) al.add(c); else if (c.type != Type.ORO) ot.add(c); }
        int[] w = {70, 22, 7, 1, 0};
        fill(d, al, 17, w, r); fill(d, ot, 7, w, r);
        return d;
    }

    /** Mazo de la IA según dificultad (0 fácil, 1 normal, 2 difícil). */
    public static List<Card> aiDeck(int level, Random r) {
        if (level == 0) return starterDeck(r);
        Race main = Race.values()[r.nextInt(5)];
        List<Card> d = new ArrayList<>();
        int golds = level == 1 ? 15 : 14;
        for (int i = 0; i < golds; i++) d.add(BASIC_GOLD);
        List<Card> al = new ArrayList<>(), ot = new ArrayList<>();
        for (Card c : ALL) {
            if (c.type == Type.ALIADO && c.race == main) al.add(c);
            else if (c.type != Type.ALIADO && c.type != Type.ORO && (c.race == main || c.race == Race.NEUTRAL)) ot.add(c);
        }
        int[] w = level == 1 ? new int[]{55, 28, 14, 3, 0} : new int[]{35, 30, 25, 8, 2};
        int nAl = level == 1 ? 17 : 18;
        fill(d, al, nAl, w, r); fill(d, ot, Game.DECK_SIZE - d.size(), w, r);
        return d;
    }
}
