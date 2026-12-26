package pl.generatory;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.List;

/** Zapis generatorow w config/generatory.json. */
public class Zapis {
    private static final Path PLIK = FabricLoader.getInstance().getConfigDir().resolve("generatory.json");
    private static final Gson GSON = new Gson();

    public static final List<Generator> LISTA = new ArrayList<>();

    /** Ustawienia wygladu okna. */
    public static class Wyglad {
        public int kolor = 0x6070F0; // -1 = taki jak wybrany generator
        public int skala = 100;
        public boolean matowy = false;
        public int tlo = -1;            // styl tla GUI, -1 = wedlug starego pola matowy
        public float guiH = 0.75f, guiS = 0.67f, guiV = 1f; // wlasny kolor

        public int styl() {
            return tlo >= 0 ? tlo : matowy ? 1 : 0;
        }
        public boolean aktywny = true; // caly modul Generatory
        public int bind = -1;          // klawisz wlacz/wylacz, -1 = brak
        public int bindNiebo = -1;
        public int bindCzastki = -1;
        public int bindAspect = -1;
        public Map<String, Integer> klawisze = new HashMap<>(); // bindy pojedynczych opcji
        public boolean aspect = true;    // aspect ratio wlaczone
        public boolean uderzenie = true;
        public float proporcje = 1.0f;   // aspect ratio 0.50 - 5.0
        public boolean niebo = false;
        public int stylNieba = 0;
        public int gwiazdy = 2;          // 0 = brak ... 3 = mnostwo
        public int rozmiarGwiazd = 1;    // 0 = male, 2 = duze
        public boolean mruganie = true;
        public boolean obrot = false;
        public int krycie = 100;         // procent
        public boolean czarnaDziura = true;
        public boolean planeta = true;
        public boolean ksiezyc = true;
        public boolean mglawica = true;
        public boolean spadajace = true;
        public int kolorGwiazd = 0xFFFFFF;
        public int kolorCzastek = 0x55FFFF;
        public int rozmiarCzastek = 1;   // 0 = male ... 3 = ogromne
        public int odstep = 1;           // 0 = gesto ... 3 = rzadko
        public boolean spadanie = true;
        public boolean czastki = false;
        public int stylCzastek = 0;
        public int stylHit = 3;          // czastki po uderzeniu: osobne ustawienia
        public int kolorHit = 0xFF5555;
        public int rozmiarHit = 1;
        public boolean przedmioty = false;       // item glow
        public boolean swiecenie = true;
        public int kolorPrzedmiotow = 0xFFFFFF;  // bialy = bez zmiany koloru
        public int kryciePrzedmiotow = 100;      // 25 - 100 procent
        public boolean matowePrzedmioty = false;
        public int mocSwiecenia = 2;             // 1 - 3
        public boolean fullbright = false, autoSprint = false, zoom = false, hud = false;
        public boolean klawiszeHud = false, celownik = false, alertZbroi = false, niskieHp = false, skok = false, slad = false, dzwiek = false, respawn = false;
        public boolean hitColor = false;
        public int kolorTrafienia = 0xFF0000; // podswietlenie trafionego
        public Map<String, Integer> opcje = new HashMap<>(); // opcje modulow
        public boolean bezTrzesienia = false, bezOgnia = false;
        public boolean viewmodel = false;
        public float vmX = 0f, vmY = 0f, vmZ = 0f; // -1 .. 1
        public float vmOffX = 0f, vmOffY = 0f, vmOffZ = 0f;
        public float vmOffRozmiar = 1f;
        public float vmRozmiar = 1f;             // 0.5 .. 1.5
    }

    private static final Path PLIK_GUI = FabricLoader.getInstance().getConfigDir().resolve("generatory-gui.json");
    public static Wyglad WYGLAD = new Wyglad();

    public static void przelacz(String id) {
        Wyglad w = WYGLAD;
        switch (id) {
            case "przedmioty" -> w.przedmioty = !w.przedmioty;
            case "iswiecenie" -> w.swiecenie = !w.swiecenie;
            case "imatowe" -> w.matowePrzedmioty = !w.matowePrzedmioty;
            case "ikrycie" -> w.kryciePrzedmiotow = w.kryciePrzedmiotow <= 25 ? 100 : w.kryciePrzedmiotow - 25;
            case "imoc" -> w.mocSwiecenia = w.mocSwiecenia % 3 + 1;
            case "fullbright" -> w.fullbright = !w.fullbright;
            case "autosprint" -> w.autoSprint = !w.autoSprint;
            case "zoom" -> w.zoom = !w.zoom;
            case "hud" -> w.hud = !w.hud;
            case "beztrzesienia" -> w.bezTrzesienia = !w.bezTrzesienia;
            case "bezognia" -> w.bezOgnia = !w.bezOgnia;
            case "klawiszehud" -> w.klawiszeHud = !w.klawiszeHud;
            case "celownik" -> w.celownik = !w.celownik;
            case "alertzbroi" -> w.alertZbroi = !w.alertZbroi;
            case "niskiehp" -> w.niskieHp = !w.niskieHp;
            case "skok" -> w.skok = !w.skok;
            case "slad" -> w.slad = !w.slad;
            case "dzwiek" -> w.dzwiek = !w.dzwiek;
            case "respawn" -> w.respawn = !w.respawn;
            case "hitcolor" -> w.hitColor = !w.hitColor;
            case "viewmodel" -> w.viewmodel = !w.viewmodel;
            case "vmreset" -> { w.vmX = 0; w.vmY = 0; w.vmZ = 0; w.vmRozmiar = 1; w.vmOffX = 0; w.vmOffY = 0; w.vmOffZ = 0; w.vmOffRozmiar = 1; }
            case "uderzenie" -> w.uderzenie = !w.uderzenie;
            case "spadanie" -> w.spadanie = !w.spadanie;
            case "mruganie" -> w.mruganie = !w.mruganie;
            case "obrot" -> w.obrot = !w.obrot;
            case "dziura" -> w.czarnaDziura = !w.czarnaDziura;
            case "planeta" -> w.planeta = !w.planeta;
            case "ksiezyc" -> w.ksiezyc = !w.ksiezyc;
            case "mglawica" -> w.mglawica = !w.mglawica;
            case "spadajace" -> w.spadajace = !w.spadajace;
            case "gwiazdy" -> w.gwiazdy = (w.gwiazdy + 1) % 4;
            case "rgwiazd" -> w.rozmiarGwiazd = (w.rozmiarGwiazd + 1) % 3;
            case "krycie" -> w.krycie = w.krycie >= 100 ? 25 : w.krycie + 25;
            case "wielkosc" -> w.rozmiarCzastek = (w.rozmiarCzastek + 1) % 4;
            case "odstep" -> w.odstep = (w.odstep + 1) % 4;
            case "hwielkosc" -> w.rozmiarHit = (w.rozmiarHit + 1) % 4;
            case "reset" -> w.proporcje = 1f;
            case "wzor" -> w.stylCzastek = Math.floorMod(w.stylCzastek + 1, Efekty.CZASTKI.length);
            case "hwzor" -> w.stylHit = Math.floorMod(w.stylHit + 1, Efekty.CZASTKI.length);
            case "szklo" -> w.tlo = 0;
            case "matowy" -> w.tlo = 1;
            // opcje generatorow z klawisza dzialaja na wszystkie generatory
            case "gwl" -> { LISTA.forEach(g -> g.wlaczony = !g.wlaczony); zapisz(); }
            case "gsciany" -> { LISTA.forEach(g -> g.przezSciany = !g.przezSciany); zapisz(); }
            case "glinia" -> { LISTA.forEach(g -> g.grubosc = g.grubosc % 5 + 1); zapisz(); }
            case "gobszar" -> { LISTA.forEach(g -> g.calyObszar = !g.calyObszar); zapisz(); }
            default -> wybierz(id);
        }
    }

    /** Bindy z wartoscia, np. "styl:3". */
    private static void wybierz(String id) {
        String[] czesci = id.split(":");
        if (czesci.length != 2) return;
        Wyglad w = WYGLAD;
        int n;
        try {
            n = Integer.parseInt(czesci[1]);
        } catch (NumberFormatException e) {
            return;
        }
        switch (czesci[0]) {
            case "styl" -> { w.stylNieba = n; w.niebo = true; }
            case "ksztalt" -> w.stylCzastek = n;
            case "kolor" -> w.kolorCzastek = n;
            case "hksztalt" -> w.stylHit = n;
            case "tkolor" -> w.kolorTrafienia = n;
            case "hkolor" -> w.kolorHit = n;
            case "gwkolor" -> w.kolorGwiazd = n;
            case "gui" -> w.kolor = n;
            case "tlo" -> w.tlo = n;
            case "ikolor" -> w.kolorPrzedmiotow = n;
            case "skala" -> w.skala = n;
            case "gkolor" -> { LISTA.forEach(g -> g.kolor = n); zapisz(); }
            default -> { }
        }
    }

    public static void zapiszWyglad() {
        try {
            Files.writeString(PLIK_GUI, GSON.toJson(WYGLAD));
        } catch (IOException e) {
            System.err.println("[Generatory] Nie mozna zapisac wygladu: " + e);
        }
    }

    public static void wczytaj() {
        try {
            if (Files.exists(PLIK_GUI)) {
                Wyglad w = GSON.fromJson(Files.readString(PLIK_GUI), Wyglad.class);
                if (w != null) WYGLAD = w;
            }
        } catch (IOException | RuntimeException e) {
            System.err.println("[Generatory] Nie mozna wczytac wygladu: " + e);
        }
        if (!Files.exists(PLIK)) return;
        try {
            List<Generator> dane = GSON.fromJson(Files.readString(PLIK),
                    new TypeToken<List<Generator>>() {}.getType());
            if (dane != null) LISTA.addAll(dane);
        } catch (IOException | RuntimeException e) {
            System.err.println("[Generatory] Nie mozna wczytac pliku: " + e);
        }
    }

    public static void zapisz() {
        try {
            Files.writeString(PLIK, GSON.toJson(LISTA));
        } catch (IOException e) {
            System.err.println("[Generatory] Nie mozna zapisac pliku: " + e);
        }
    }
}
