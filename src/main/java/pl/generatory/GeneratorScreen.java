package pl.generatory;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.ClickableWidget;
import net.minecraft.client.gui.widget.SliderWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.client.util.InputUtil;
import net.minecraft.text.Text;
import net.minecraft.util.Util;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Function;

/** Menu: kategorie po lewej, kafelek modulu i wysuwane opcje z prawej. */
public class GeneratorScreen extends Screen {
    private static int wybrany = 0;
    private boolean ciagnieSuwak = false;
    private static int rzad = 0;    // pierwszy widoczny rzad kafelkow

    private static int kategoria = 0;   // 0 = wszystkie, 1 = swiat, 2 = efekty, 3 = obraz
    private static final String[] KATEGORIE = {"Świat", "Efekty", "Obraz", "HUD"};
    private static final int[][] W_KATEGORII = {{0, 1, 7, 8, 20}, {2, 4, 21, 17, 18, 19}, {3, 5, 6, 9, 11, 12}, {10, 13, 14, 15, 16}};
    private static final String[] MODULY = {"Generatory", "Niebo", "Cząstki", "Aspect ratio",
            "Hit particles", "Item glow", "Viewmodel",
            "Fullbright", "AutoSprint", "Zoom", "HUD", "No shake", "No fire",
            "Keystrokes", "Celownik", "Armor alert", "Low HP", "JumpCircle", "Trail", "HitSound", "AutoRespawn", "HitColor"};
    // moduly od numeru 7: tylko wlacz/wylacz i bind
    private static final String[] PROSTE = {"fullbright", "autosprint", "zoom", "hud", "beztrzesienia", "bezognia",
            "klawiszehud", "celownik", "alertzbroi", "niskiehp", "skok", "slad", "dzwiek", "respawn", "hitcolor"};
    private static String szukaj = "";

    /** Numery kafelkow z wybranej kategorii, pasujace do wyszukiwarki. */
    private static List<Integer> lista() {
        List<Integer> wynik = new ArrayList<>();
        String fraza = szukaj.trim().toLowerCase(java.util.Locale.ROOT);
        // szukanie przeglada wszystkie kategorie
        for (int nr = 0; nr < MODULY.length; nr++) {
            int numer = nr;
            if (fraza.isEmpty() && java.util.Arrays.stream(W_KATEGORII[kategoria]).noneMatch(i -> i == numer)) continue;
            if (MODULY[nr].toLowerCase(java.util.Locale.ROOT).contains(fraza)) wynik.add(nr);
        }
        return wynik;
    }

    private static int rzedy() {
        return Math.max(3, (lista().size() + 2) / 3);
    }

    private static boolean widoczny(int nr) {
        int p = lista().indexOf(nr);
        return p >= 0 && p / 3 >= rzad && p / 3 < rzad + 3;
    }
    private static boolean zakladkaWyglad = false;
    private static final int[] KOLORY = {
            0x55FF55, 0x55FFFF, 0x5599FF, 0xAA55FF,
            0xFF55CC, 0xFF5555, 0xFFAA00, 0xFFFF55};

    private static final int[] KOLORY_GWIAZD = {
            0xFFFFFF, 0xFFFF55, 0xFFAA00, 0xFF5555,
            0xFF55CC, 0xAA55FF, 0x5599FF, 0x55FFFF};

    private TextFieldWidget pole1;
    private TextFieldWidget pole2;
    private String info = "";

    private static int akcent = 0xFF55FF55;
    private float skala = 1;
    private long startMenu;                                  // animacja otwierania
    private int lewo;   // lewa krawedz glownego okna
    private int gora;   // gorna krawedz glownego okna
    private int ox;     // wysuwany panel
    private int oy;
    private boolean opcje = false;
    private int panel = 0;          // wysuniety: 0 = generatory, 1 = niebo, 2 = czastki, 3 = aspect ratio, 4 = po hicie, 5 = przedmioty, 6 = viewmodel
    private int stronaNieba;        // 0 = styl, 1 = gwiazdy, 2 = obiekty
    private int czekaNaBind = -1;    // ktory kafelek czeka na klawisz, -1 = zaden
    private long startWysuwania;
    private String czekaOpcja = null;   // ktora opcja czeka na klawisz
    private final List<ClickableWidget> wysuwane = new ArrayList<>();
    private final List<Integer> bazoweX = new ArrayList<>();

    private static final net.minecraft.text.Style STYL =
            net.minecraft.text.Style.EMPTY.withFont(net.minecraft.util.Identifier.of("kvxcvis", "gui"));

    private static Text czcionka(String s) {
        return Text.literal(s).setStyle(STYL);
    }

    private static void napis(DrawContext c, net.minecraft.client.font.TextRenderer tr, String s, int x, int y, int kolor) {
        c.drawText(tr, czcionka(s), x, y, kolor, false);
    }

    private static void napis(DrawContext c, net.minecraft.client.font.TextRenderer tr, Text t, int x, int y, int kolor) {
        napis(c, tr, t.getString(), x, y, kolor);
    }

    private static void srodek(DrawContext c, net.minecraft.client.font.TextRenderer tr, String s, int x, int y, int kolor) {
        napis(c, tr, s, x - tr.getWidth(czcionka(s)) / 2, y, kolor);
    }

    private static void srodek(DrawContext c, net.minecraft.client.font.TextRenderer tr, Text t, int x, int y, int kolor) {
        srodek(c, tr, t.getString(), x, y, kolor);
    }

    public GeneratorScreen() {
        super(Text.literal("KVXCvis"));
    }

    @Override
    protected void init() {
        wybrany = Math.max(0, Math.min(wybrany, Zapis.LISTA.size() - 1));
        wysuwane.clear();
        bazoweX.clear();

        int potrzeba = opcje ? 610 : 436;
        skala = Math.min(Zapis.WYGLAD.skala / 100f,
                Math.min(width / (float) potrzeba, height / 224f));
        int vw = (int) (width / skala);
        int vh = (int) (height / skala);
        lewo = (vw - (opcje ? 174 : 0) - 420) / 2;
        gora = (vh - 210) / 2;
        ox = vw - 171;
        oy = (vh - 208) / 2;

        for (int i = 0; i < KATEGORIE.length; i++) zakladka(KATEGORIE[i], 40 + i * 18, false, i);
        zakladka("Wygląd", 128, true, -1);
        if (!zakladkaWyglad) {
            TextFieldWidget szukajka = new TextFieldWidget(textRenderer, lewo + 312, gora + 14, 96, 10,
                    Text.literal("Szukaj"));
            szukajka.setDrawsBackground(false);
            szukajka.setMaxLength(20);
            szukajka.setPlaceholder(czcionka("Szukaj..."));
            szukajka.setRenderTextProvider((t, i) -> czcionka(t).asOrderedText());
            szukajka.setText(szukaj);
            szukajka.setChangedListener(t -> {
                szukaj = t;
                rzad = 0;
            });
            addDrawableChild(szukajka);
        }
        if (zakladkaWyglad) initWyglad();
        if (opcje) {
            if (panel == 1) initNiebo();
            else if (panel == 2) initCzastki();
            else if (panel == 3) initAspect();
            else if (panel == 4) initHit();
            else if (panel == 5) initPrzedmioty();
            else if (panel == 6) initViewmodel();
            else if (panel == 7) initHitColor();
            else if (panel >= 100) initProsty(panel - 100);
            else initOpcje();
        }
    }

    private void zakladka(String tekst, int y, boolean wyglad, int nr) {
        addDrawableChild(new Boczny(lewo + 6, gora + y, 76, 17, Text.literal(tekst), b -> {
            zakladkaWyglad = wyglad;
            if (!wyglad) {
                kategoria = nr;
                szukaj = "";
                rzad = 0;
            }
            czekaNaBind = -1;
            opcje = false;
            clearAndInit();
        }, () -> zakladkaWyglad == wyglad && (wyglad || kategoria == nr)));
    }

    private static final String[] TLA = {"Szkło", "Matowy", "Przezroczyste", "Czarne", "Kolorowe", "Neon"};
    private Integer nowaSkala = null;   // wielkosc wybrana na suwaku, czeka na puszczenie myszy

    private void initWyglad() {
        Zapis.Wyglad w = Zapis.WYGLAD;
        int x = lewo + 100;
        for (int i = 0; i < KOLORY.length; i++) {
            int kolor = KOLORY[i];
            bindowalny(wyborWygladu("", x + i * 19, 26, 17, () -> w.kolor = kolor, () -> w.kolor == kolor), "gui:" + kolor);
        }
        bindowalny(wyborWygladu("Jak generator", x + 156, 26, 94, () -> w.kolor = -1, () -> w.kolor == -1), "gui:-1");

        // wlasny kolor
        addDrawableChild(new Pasek(x, gora + 70, "Barwa", w.guiH, v -> { w.guiH = v; wlasnyKolor(); }));
        addDrawableChild(new Pasek(x, gora + 85, "Nasycenie", w.guiS, v -> { w.guiS = v; wlasnyKolor(); }));
        addDrawableChild(new Pasek(x, gora + 100, "Jasność", w.guiV, v -> { w.guiV = v; wlasnyKolor(); }));

        // wielkosc od 50% do 150%
        addDrawableChild(new Pasek(x, gora + 128, "Wielkość", (w.skala - 50) / 100f,
                v -> nowaSkala = 50 + Math.round(v * 20) * 5) {
            @Override
            protected void updateMessage() {
                setMessage(Text.literal("Wielkość: " + (50 + Math.round((float) value * 20) * 5) + "%"));
            }
        });

        for (int i = 0; i < TLA.length; i++) {
            int nr = i;
            bindowalny(wyborWygladu(TLA[i], x + (i % 3) * 84, 144 + (i / 3) * 16, 82,
                    () -> w.tlo = nr, () -> w.styl() == nr), "tlo:" + nr);
        }
    }

    private static void wlasnyKolor() {
        Zapis.Wyglad w = Zapis.WYGLAD;
        w.kolor = MathHelper.hsvToRgb(Math.min(0.999f, w.guiH), w.guiS, w.guiV) & 0xFFFFFF;
    }

    private Szklany wyborWygladu(String tekst, int x, int y, int szer, Runnable akcja, BooleanSupplier wybrane) {
        return addDrawableChild(new Szklany(x, gora + y + 26, szer, 15, Text.literal(tekst), b -> {
            akcja.run();
            Zapis.zapiszWyglad();
            clearAndInit();
        }, wybrane));
    }

    private <T extends ClickableWidget> T wysuwany(T widget) {
        wysuwane.add(widget);
        bazoweX.add(widget.getX());
        return addDrawableChild(widget);
    }

    private void initNiebo() {
        Zapis.Wyglad w = Zapis.WYGLAD;
        String[] strony = {"Styl", "Gwiazdy", "Obiekty"};
        int[] sx = {40, 70, 117};
        int[] sw = {28, 45, 43};
        for (int i = 0; i < 3; i++) {
            int nr = i;
            wysuwany(new Szklany(ox + sx[i], oy + 4, sw[i], 15, Text.literal(strony[i]), b -> {
                stronaNieba = nr;
                clearAndInit();
            }, () -> stronaNieba == nr));
        }
        bindowalny(opcjaNieba(w.niebo ? "Niebo włączone" : "Niebo wyłączone", 6, 170, 152,
                () -> w.niebo = !w.niebo, () -> w.niebo), "kafelek1");
        if (stronaNieba == 0) {
            for (int i = 0; i < Niebo.NAZWY.length; i++) {
                int styl = i;
                wysuwany(new Miniatura(ox + 6 + (i % 2) * 77, oy + 21 + (i / 2) * 24, styl, b -> {
                    w.stylNieba = styl;
                    w.niebo = true;
                    Zapis.zapiszWyglad();
                    clearAndInit();
                }));
            }
            return;
        }
        if (stronaNieba == 2) {
            przelacznik("dziura", "Czarna dziura", 6, 33, 152, () -> w.czarnaDziura);
            przelacznik("planeta", "Planeta z pierścieniem", 6, 53, 152, () -> w.planeta);
            przelacznik("ksiezyc", "Księżyc", 6, 73, 152, () -> w.ksiezyc);
            przelacznik("mglawica", "Mgławica", 6, 93, 152, () -> w.mglawica);
            przelacznik("spadajace", "Spadające gwiazdy", 6, 113, 152, () -> w.spadajace);
            for (int i = 0; i < KOLORY_GWIAZD.length; i++) {
                int kolor = KOLORY_GWIAZD[i];
                bindowalny(opcjaNieba("", 7 + i * 19, 150, 17, () -> w.kolorGwiazd = kolor, () -> w.kolorGwiazd == kolor), "gwkolor:" + kolor);
            }
            return;
        }
        String[] ilosc = {"brak", "mało", "dużo", "mnóstwo"};
        String[] rozmiar = {"małe", "średnie", "duże"};
        bindowalny(opcjaNieba("Gwiazdy: " + ilosc[Math.floorMod(w.gwiazdy, 4)], 6, 33, 152,
                () -> w.gwiazdy = (w.gwiazdy + 1) % 4, () -> false), "gwiazdy");
        bindowalny(opcjaNieba("Rozmiar: " + rozmiar[Math.floorMod(w.rozmiarGwiazd, 3)], 6, 53, 152,
                () -> w.rozmiarGwiazd = (w.rozmiarGwiazd + 1) % 3, () -> false), "rgwiazd");
        przelacznik("mruganie", "Mruganie", 6, 73, 75, () -> w.mruganie);
        przelacznik("obrot", "Obrót", 83, 73, 75, () -> w.obrot);
        bindowalny(opcjaNieba("Krycie: " + w.krycie + "%", 6, 93, 152,
                () -> w.krycie = w.krycie >= 100 ? 25 : w.krycie + 25, () -> false), "krycie");
    }

    private void initAspect() {
        Zapis.Wyglad w = Zapis.WYGLAD;
        wysuwany(new Proporcje(ox + 7, oy + 40, 150, 16));
        bindowalny(opcjaNieba("Reset (1.0)", 6, 64, 152, () -> w.proporcje = 1f, () -> false), "reset");
        String[] nazwy = {"4:3", "16:10", "5:4", "16:9"};
        float[] wartosci = {0.75f, 0.9f, 0.703f, 1f};
        for (int i = 0; i < nazwy.length; i++) {
            float p = wartosci[i];
            opcjaNieba(nazwy[i], 6 + (i % 2) * 77, 88 + (i / 2) * 20, 75, () -> {
                w.proporcje = p;
                w.aspect = true;
            }, () -> w.aspect && Math.abs(w.proporcje - p) < 0.005f);
        }
        bindowalny(opcjaNieba(w.aspect ? "Aspect ratio włączone" : "Aspect ratio wyłączone", 6, 170, 152,
                () -> w.aspect = !w.aspect, () -> w.aspect), "kafelek3");
    }

    private void initPrzedmioty() {
        Zapis.Wyglad w = Zapis.WYGLAD;
        przelacznik("iswiecenie", "Świecenie", 6, 24, 152, () -> w.swiecenie);
        przelacznik("imatowe", "Matowe", 6, 44, 152, () -> w.matowePrzedmioty);
        bindowalny(opcjaNieba("Krycie: " + w.kryciePrzedmiotow + "%", 6, 64, 152,
                () -> Zapis.przelacz("ikrycie"), () -> false), "ikrycie");
        bindowalny(opcjaNieba("Siła świecenia: " + w.mocSwiecenia, 6, 144, 152,
                () -> Zapis.przelacz("imoc"), () -> false), "imoc");
        for (int i = 0; i < KOLORY.length; i++) {
            int kolor = KOLORY[i];
            bindowalny(opcjaNieba("", 7 + i * 19, 100, 17, () -> w.kolorPrzedmiotow = kolor,
                    () -> w.kolorPrzedmiotow == kolor), "ikolor:" + kolor);
        }
        bindowalny(opcjaNieba("Bez koloru", 6, 122, 152, () -> w.kolorPrzedmiotow = 0xFFFFFF,
                () -> w.kolorPrzedmiotow == 0xFFFFFF), "ikolor:" + 0xFFFFFF);
        bindowalny(opcjaNieba(w.przedmioty ? "Item glow włączone" : "Item glow wyłączone", 6, 170, 152,
                () -> w.przedmioty = !w.przedmioty, () -> w.przedmioty), "kafelek5");
    }

    private static boolean drugaReka = false;

    private void initViewmodel() {
        Zapis.Wyglad w = Zapis.WYGLAD;
        wysuwany(new Suwak(ox + 7, oy + 24, "X (na boki)", -1, 1, drugaReka ? w.vmOffX : w.vmX,
                v -> { if (drugaReka) w.vmOffX = v; else w.vmX = v; }));
        wysuwany(new Suwak(ox + 7, oy + 48, "Y (góra/dół)", -1, 1, drugaReka ? w.vmOffY : w.vmY,
                v -> { if (drugaReka) w.vmOffY = v; else w.vmY = v; }));
        wysuwany(new Suwak(ox + 7, oy + 72, "Z (dalej/bliżej)", -1, 1, drugaReka ? w.vmOffZ : w.vmZ,
                v -> { if (drugaReka) w.vmOffZ = v; else w.vmZ = v; }));
        wysuwany(new Suwak(ox + 7, oy + 96, "Rozmiar", 0.5f, 1.5f, drugaReka ? w.vmOffRozmiar : w.vmRozmiar,
                v -> { if (drugaReka) w.vmOffRozmiar = v; else w.vmRozmiar = v; }));
        opcjaNieba(drugaReka ? "Ręka: druga" : "Ręka: główna", 6, 146, 152,
                () -> drugaReka = !drugaReka, () -> drugaReka);
        bindowalny(opcjaNieba("Reset", 6, 122, 152, () -> Zapis.przelacz("vmreset"), () -> false), "vmreset");
        bindowalny(opcjaNieba(w.viewmodel ? "Viewmodel włączony" : "Viewmodel wyłączony", 6, 170, 152,
                () -> w.viewmodel = !w.viewmodel, () -> w.viewmodel), "kafelek6");
    }

    private void initHit() {
        Zapis.Wyglad w = Zapis.WYGLAD;
        for (int i = 0; i < Efekty.CZASTKI.length; i++) {
            int wzor = i;
            bindowalny(wysuwany(new Ikona(ox + 6 + (i % 5) * 31, oy + 33 + (i / 5) * 18, wzor, b -> {
                w.stylHit = wzor;
                Zapis.zapiszWyglad();
                clearAndInit();
            }, () -> w.stylHit == wzor)), "hksztalt:" + wzor);
        }
        for (int i = 0; i < KOLORY.length; i++) {
            int kolor = KOLORY[i];
            bindowalny(opcjaNieba("", 7 + i * 19, 80, 17, () -> w.kolorHit = kolor, () -> w.kolorHit == kolor), "hkolor:" + kolor);
        }
        String[] wielkosc = {"małe", "średnie", "duże", "ogromne"};
        bindowalny(opcjaNieba("Wielkość: " + wielkosc[Math.floorMod(w.rozmiarHit, 4)], 6, 103, 152,
                () -> w.rozmiarHit = (w.rozmiarHit + 1) % 4, () -> false), "hwielkosc");
        bindowalny(opcjaNieba(w.uderzenie ? "Hit particles włączone" : "Hit particles wyłączone", 6, 170, 152,
                () -> w.uderzenie = !w.uderzenie, () -> w.uderzenie), "kafelek4");
    }

    private void initProsty(int nr) {
        String[][] lista = Opcje.LISTA[nr - 7];
        for (int i = 0; i < lista.length; i++) {
            String[] o = lista[i];
            int teraz = Math.floorMod(Opcje.o(o[0]), o.length - 2);
            opcjaNieba(o[1] + ": " + o[teraz + 2], 6, 28 + i * 22, 152,
                    () -> Zapis.WYGLAD.opcje.put(o[0], (teraz + 1) % (o.length - 2)), () -> false);
        }
    }

    private void initHitColor() {
        Zapis.Wyglad w = Zapis.WYGLAD;
        for (int i = 0; i < KOLORY.length; i++) {
            int kolor = KOLORY[i];
            bindowalny(opcjaNieba("", 7 + i * 19, 38, 17, () -> w.kolorTrafienia = kolor,
                    () -> w.kolorTrafienia == kolor), "tkolor:" + kolor);
        }
        bindowalny(opcjaNieba("Czerwony", 6, 62, 152, () -> w.kolorTrafienia = 0xFF0000,
                () -> w.kolorTrafienia == 0xFF0000), "tkolor:" + 0xFF0000);
        bindowalny(opcjaNieba(w.hitColor ? "HitColor włączony" : "HitColor wyłączony", 6, 170, 152,
                () -> w.hitColor = !w.hitColor, () -> w.hitColor), "hitcolor");
    }

    private void initCzastki() {
        Zapis.Wyglad w = Zapis.WYGLAD;
        for (int i = 0; i < Efekty.CZASTKI.length; i++) {
            int wzor = i;
            bindowalny(wysuwany(new Ikona(ox + 6 + (i % 5) * 31, oy + 33 + (i / 5) * 18, wzor, b -> {
                w.stylCzastek = wzor;
                Zapis.zapiszWyglad();
                clearAndInit();
            }, () -> w.stylCzastek == wzor)), "ksztalt:" + wzor);
        }
        for (int i = 0; i < KOLORY.length; i++) {
            int kolor = KOLORY[i];
            bindowalny(opcjaNieba("", 7 + i * 19, 80, 17, () -> w.kolorCzastek = kolor, () -> w.kolorCzastek == kolor), "kolor:" + kolor);
        }
        String[] wielkosc = {"małe", "średnie", "duże", "ogromne"};
        String[] odstep = {"gęsto", "normalnie", "luźno", "rzadko"};
        bindowalny(opcjaNieba("Wielkość: " + wielkosc[Math.floorMod(w.rozmiarCzastek, 4)], 6, 103, 152,
                () -> w.rozmiarCzastek = (w.rozmiarCzastek + 1) % 4, () -> false), "wielkosc");
        bindowalny(opcjaNieba("Odstęp: " + odstep[Math.floorMod(w.odstep, 4)], 6, 123, 152,
                () -> w.odstep = (w.odstep + 1) % 4, () -> false), "odstep");
        przelacznik("spadanie", "Spadanie", 6, 143, 152, () -> w.spadanie);
        bindowalny(opcjaNieba(w.czastki ? "Cząstki włączone" : "Cząstki wyłączone", 6, 170, 152,
                () -> w.czastki = !w.czastki, () -> w.czastki), "kafelek2");
    }

    private Szklany opcjaNieba(String tekst, int x, int y, int szer, Runnable akcja, BooleanSupplier wybrane) {
        return wysuwany(new Szklany(ox + x, oy + y, szer, 16, Text.literal(tekst), b -> {
            akcja.run();
            Zapis.zapiszWyglad();
            clearAndInit();
        }, wybrane));
    }

    /** Opcja wl/wyl, ktora mozna zbindowac scrollem. */
    private void przelacznik(String id, String tekst, int x, int y, int szer, BooleanSupplier wlaczone) {
        Szklany s = new Szklany(ox + x, oy + y, szer, 16, Text.literal(tekst), b -> {
            Zapis.przelacz(id);
            Zapis.zapiszWyglad();
            clearAndInit();
        }, wlaczone);
        bindowalny(s, id);
        wysuwany(s);
    }

    /** Pozwala zbindowac przycisk scrollem i pokazuje przypisany klawisz. */
    private void bindowalny(Szklany s, String id) {
        s.bindId = id;
        if (id.equals(czekaOpcja)) {
            s.setMessage(Text.literal("..."));
        } else if (Zapis.WYGLAD.klawisze.containsKey(id)) {
            String klawisz = "[" + nazwa(Zapis.WYGLAD.klawisze.get(id)) + "]";
            String tekst = s.getMessage().getString();
            s.setMessage(Text.literal(textRenderer.trimToWidth(
                    tekst.isEmpty() ? klawisz : tekst + " " + klawisz, s.getWidth() - 2)));
        }
    }

    private static String nazwa(int kod) {
        return InputUtil.fromKeyCode(kod, 0).getLocalizedText().getString();
    }

    private void initOpcje() {
        przycisk("<", 6, 4, 14, 14, () -> zmien(-1));
        przycisk(">", 92, 4, 14, 14, () -> zmien(1));
        przycisk("+", 124, 4, 16, 14, () -> {
            Zapis.LISTA.add(new Generator());
            wybrany = Zapis.LISTA.size() - 1;
            Zapis.zapisz();
            info = "";
            clearAndInit();
        });
        przycisk("X", 144, 4, 14, 14, () -> {
            if (aktualny() == null) return;
            Zapis.LISTA.remove(wybrany);
            Zapis.zapisz();
            info = "";
            clearAndInit();
        });

        TextFieldWidget nazwa = new TextFieldWidget(textRenderer, ox + 10, oy + 25, 144, 9, Text.literal("Nazwa"));
        nazwa.setDrawsBackground(false);
        nazwa.setMaxLength(14);
        nazwa.setPlaceholder(Text.literal("Nazwa"));
        if (aktualny() != null) nazwa.setText(aktualny().nazwa);
        nazwa.setChangedListener(t -> {
            aktualnyLubNowy().nazwa = t;
            Zapis.zapisz();
        });
        wysuwany(nazwa);

        pole1 = pole(50, aktualny() == null ? null : aktualny().rog1);
        przycisk("Patrzę", 110, 50, 48, 15, () -> zaznacz(1));
        pole2 = pole(80, aktualny() == null ? null : aktualny().rog2);
        przycisk("Patrzę", 110, 80, 48, 15, () -> zaznacz(2));
        przycisk("Zapisz kordy", 6, 99, 152, 15, this::zapiszWpisane);

        opcja(6, 118, "gwl", g -> g.wlaczony ? "Włączony" : "Wyłączony", g -> g.wlaczony = !g.wlaczony);
        opcja(83, 118, "gsciany", g -> "Ściany: " + (g.przezSciany ? "tak" : "nie"), g -> g.przezSciany = !g.przezSciany);
        opcja(6, 136, "glinia", g -> "Linia: " + g.grubosc, g -> g.grubosc = g.grubosc % 5 + 1);
        opcja(83, 136, "gobszar", g -> g.calyObszar ? "Cały obszar" : "Bloki", g -> g.calyObszar = !g.calyObszar);

        for (int i = 0; i < KOLORY.length; i++) {
            int kolor = KOLORY[i];
            Szklany s = new Szklany(ox + 7 + i * 19, oy + 166, 17, 17, Text.empty(), b -> {
                aktualnyLubNowy().kolor = kolor;
                Zapis.zapisz();
            });
            bindowalny(s, "gkolor:" + kolor);
            wysuwany(s);
        }
    }

    private void opcja(int x, int y, String id, Function<Generator, String> napis, Consumer<Generator> zmiana) {
        Generator teraz = aktualny() == null ? new Generator() : aktualny();
        Szklany s = new Szklany(ox + x, oy + y, 75, 15, Text.literal(napis.apply(teraz)), b -> {
            Generator g = aktualnyLubNowy();
            zmiana.accept(g);
            Zapis.zapisz();
            clearAndInit();
        });
        bindowalny(s, id);
        wysuwany(s);
    }

    private void przycisk(String tekst, int x, int y, int szer, int wys, Runnable akcja) {
        wysuwany(new Szklany(ox + x, oy + y, szer, wys, Text.literal(tekst), b -> akcja.run()));
    }

    private TextFieldWidget pole(int y, int[] kordy) {
        TextFieldWidget p = new TextFieldWidget(textRenderer, ox + 10, oy + y + 3, 96, 10, Text.literal("x y z"));
        p.setDrawsBackground(false);
        p.setMaxLength(40);
        if (kordy != null) p.setText(kordy[0] + " " + kordy[1] + " " + kordy[2]);
        return wysuwany(p);
    }

    private Generator aktualny() {
        return Zapis.LISTA.isEmpty() ? null : Zapis.LISTA.get(wybrany);
    }

    private Generator aktualnyLubNowy() {
        if (Zapis.LISTA.isEmpty()) {
            Zapis.LISTA.add(new Generator());
            wybrany = 0;
        }
        return Zapis.LISTA.get(wybrany);
    }

    private void zmien(int o) {
        if (Zapis.LISTA.isEmpty()) return;
        wybrany = Math.floorMod(wybrany + o, Zapis.LISTA.size());
        info = "";
        clearAndInit();
    }

    private void zaznacz(int rog) {
        if (client == null || client.player == null) return;
        HitResult cel = client.player.raycast(64, 0, false);
        if (cel.getType() != HitResult.Type.BLOCK) {
            info = "Nie patrzysz na blok";
            return;
        }
        BlockPos p = ((BlockHitResult) cel).getBlockPos();
        ustaw(rog, new int[]{p.getX(), p.getY(), p.getZ()});
        zakoncz();
    }

    private void zapiszWpisane() {
        int[] a = czytaj(pole1.getText());
        int[] b = czytaj(pole2.getText());
        if (a == null || b == null) {
            info = "Wpisz: x y z w obu polach";
            return;
        }
        ustaw(1, a);
        ustaw(2, b);
        zakoncz();
    }

    private static int[] czytaj(String tekst) {
        String[] czesci = tekst.trim().split("[\\s,]+");
        if (czesci.length != 3) return null;
        try {
            return new int[]{Integer.parseInt(czesci[0]), Integer.parseInt(czesci[1]),
                    Integer.parseInt(czesci[2])};
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private void ustaw(int rog, int[] kordy) {
        Generator g = aktualnyLubNowy();
        String wymiar = client.world.getRegistryKey().getValue().toString();
        // rog z innego wymiaru nie pasuje do nowego
        if (g.wymiar != null && !g.wymiar.equals(wymiar)) {
            g.rog1 = null;
            g.rog2 = null;
        }
        g.wymiar = wymiar;
        if (rog == 1) g.rog1 = kordy;
        else g.rog2 = kordy;
    }

    private void zakoncz() {
        Zapis.zapisz();
        Generator g = aktualny();
        info = g.rozmiar() > Generator.MAX_BLOKOW ? "Za duży obszar!" : "Zapisano";
        clearAndInit();
    }

    private int kolorAktualny() {
        return 0xFF000000 | (aktualny() == null ? KOLORY[0] : aktualny().kolor);
    }

    private static int alfa(int a, int rgb) {
        return (a << 24) | (rgb & 0xFFFFFF);
    }

    /** Jaka czesc piksela naroznika lezy w kole o promieniu r. */
    private static float pokrycie(int r, int i, int j) {
        double dx = r - j - 0.5;
        double dy = r - i - 0.5;
        return (float) Math.max(0, Math.min(1, r - Math.sqrt(dx * dx + dy * dy) + 0.5));
    }

    private static void rogi(DrawContext c, int x, int y, int w, int h, int i, int j, int kolor, float moc) {
        int a = Math.round((kolor >>> 24) * moc);
        if (a <= 0) return;
        int k = alfa(a, kolor);
        c.fill(x + j, y + i, x + j + 1, y + i + 1, k);
        c.fill(x + w - 1 - j, y + i, x + w - j, y + i + 1, k);
        c.fill(x + j, y + h - 1 - i, x + j + 1, y + h - i, k);
        c.fill(x + w - 1 - j, y + h - 1 - i, x + w - j, y + h - i, k);
    }

    private static float gestosc = 1;   // ile pikseli ekranu ma jednostka menu

    /** Wciecie wiersza i w narozniku o promieniu r. */
    private static float wciecie(int r, int i) {
        float d = r - i - 0.5f;
        return d <= 0 ? 0 : (float) (r - Math.sqrt(Math.max(0, r * r - d * d)));
    }

    private static void ksztalt(DrawContext c, int x, int y, int w, int h, int r, int kolor, boolean obwod) {
        float g = gestosc;
        c.getMatrices().push();
        c.getMatrices().scale(1 / g, 1 / g, 1);
        int x0 = Math.round(x * g), y0 = Math.round(y * g);
        int x1 = Math.round((x + w) * g), y1 = Math.round((y + h) * g);
        int pr = Math.min(Math.round(r * g), Math.min(x1 - x0, y1 - y0) / 2);
        int gr = Math.max(1, Math.round(g * 0.6f));
        int a = kolor >>> 24;
        for (int py = y0; py < y1; py++) {
            int i = Math.min(py - y0, y1 - 1 - py);
            if (i >= pr && !obwod) {
                // caly prosty srodek jednym prostokatem
                int koniec = y1 - pr;
                c.fill(x0, py, x1, koniec, kolor);
                py = koniec - 1;
                continue;
            }
            float wc = i < pr ? wciecie(pr, i) : 0;
            int calk = (int) Math.ceil(wc);
            int skraj = alfa(Math.round(a * (calk - wc)), kolor);
            if (calk > 0 && (skraj >>> 24) > 0) {
                c.fill(x0 + calk - 1, py, x0 + calk, py + 1, skraj);
                c.fill(x1 - calk, py, x1 - calk + 1, py + 1, skraj);
            }
            if (!obwod || i < gr) {
                c.fill(x0 + calk, py, x1 - calk, py + 1, kolor);
            } else {
                int dalej = i < pr ? (int) Math.ceil(wciecie(pr, i - gr)) : 0;
                int ile = Math.max(gr, dalej - calk);
                c.fill(x0 + calk, py, x0 + calk + ile, py + 1, kolor);
                c.fill(x1 - calk - ile, py, x1 - calk, py + 1, kolor);
            }
        }
        c.getMatrices().pop();
    }

    private static void pole(DrawContext c, int x, int y, int w, int h, int r, int kolor) {
        ksztalt(c, x, y, w, h, r, kolor, false);
    }

    private static void rama(DrawContext c, int x, int y, int w, int h, int r, int kolor) {
        ksztalt(c, x, y, w, h, r, kolor, true);
    }

    /** Miekka poswiata dookola. */
    private static void poswiata(DrawContext c, int x, int y, int w, int h, int r, int rgb, int zasieg) {
        for (int i = 1; i <= zasieg; i++) {
            int a = 70 * (zasieg + 1 - i) * (zasieg + 1 - i) / (zasieg * zasieg);
            rama(c, x - i, y - i, w + 2 * i, h + 2 * i, r + i, alfa(a, rgb));
        }
    }

    /** Karta grupujaca opcje. */
    private static void karta(DrawContext c, int x, int y, int w, int h) {
        pole(c, x, y, w, h, 5, 0x38000000);
        rama(c, x, y, w, h, 5, 0x18FFFFFF);
    }

    private int kolorGui() {
        return Zapis.WYGLAD.kolor == -1 ? kolorAktualny() : 0xFF000000 | Zapis.WYGLAD.kolor;
    }

    /** Mieszanie dwoch kolorow, t od 0 do 1. */
    private static int mieszaj(int a, int b, float t) {
        int wynik = 0;
        for (int p = 0; p <= 24; p += 8) {
            int x = a >>> p & 255;
            int y = b >>> p & 255;
            wynik |= Math.round(x + (y - x) * t) << p;
        }
        return wynik;
    }

    /** Ramka przechodzaca od koloru gory do koloru dolu. */
    private static void ramaNeon(DrawContext c, int x, int y, int w, int h, int r, int gora, int dol) {
        c.fill(x + r, y, x + w - r, y + 1, gora);
        c.fill(x + r, y + h - 1, x + w - r, y + h, dol);
        c.fillGradient(x, y + r, x + 1, y + h - r, gora, dol);
        c.fillGradient(x + w - 1, y + r, x + w, y + h - r, gora, dol);
        for (int i = 0; i < r; i++) {
            for (int j = 0; j < r; j++) {
                float wewnatrz = i > 0 && j > 0 ? pokrycie(r - 1, i - 1, j - 1) : 0;
                float moc = pokrycie(r, i, j) - wewnatrz;
                int a = Math.round((gora >>> 24) * moc);
                int b = Math.round((dol >>> 24) * moc);
                if (a > 0) {
                    c.fill(x + j, y + i, x + j + 1, y + i + 1, alfa(a, gora));
                    c.fill(x + w - 1 - j, y + i, x + w - j, y + i + 1, alfa(a, gora));
                }
                if (b > 0) {
                    c.fill(x + j, y + h - 1 - i, x + j + 1, y + h - i, alfa(b, dol));
                    c.fill(x + w - 1 - j, y + h - 1 - i, x + w - j, y + h - i, alfa(b, dol));
                }
            }
        }
    }

    private void tafla(DrawContext context, int x, int y, int w, int h) {
        for (int i = 1; i <= 6; i++) {
            rama(context, x - i, y - i, w + 2 * i, h + 2 * i, 10 + i, alfa(42 - 6 * i, 0));
        }
        int styl = Zapis.WYGLAD.styl();
        int k = kolorGui();
        int tlo = switch (styl) {
            case 1 -> 0xFF15161C;
            case 2 -> 0x50101014;
            case 3 -> 0xFF000000;
            case 4 -> 0xD0141014;
            case 5 -> 0xE808060C;
            default -> 0xEE121318;
        };
        pole(context, x, y, w, h, 10, tlo);
        if (styl == 4) context.fillGradient(x + 3, y + 10, x + w - 3, y + h - 10, alfa(0x58, k), alfa(0x10, k));
        if (styl == 5) {
            poswiata(context, x, y, w, h, 10, k, 4);
            ramaNeon(context, x, y, w, h, 10, alfa(0xFF, k), alfa(0x70, k));
            return;
        }
        rama(context, x, y, w, h, 10, 0x24FFFFFF);
    }

    /** O ile panel opcji jest jeszcze schowany za prawa krawedzia. */
    private int przesuniecie() {
        float t = Math.min(1f, (Util.getMeasuringTimeMs() - startWysuwania) / 220f);
        float reszta = 1 - t;
        return (int) (180 * reszta * reszta * reszta);
    }

    private int kartaX(int nr) {
        return lewo + 96 + (Math.max(0, lista().indexOf(nr)) % 3) * 108;
    }

    private int kartaY(int nr) {
        return gora + 46 + (Math.max(0, lista().indexOf(nr)) / 3 - rzad) * 53;
    }

    private boolean naKarcie(int nr, double x, double y) {
        return !zakladkaWyglad && widoczny(nr) && x >= kartaX(nr) && x < kartaX(nr) + 102 && y >= kartaY(nr) && y < kartaY(nr) + 48;
    }

    @Override
    public void renderBackground(DrawContext context, int mouseX, int mouseY, float delta) {
        // rozmycie swiata za oknem, jesli wybrane jest szklo
        if (Zapis.WYGLAD.styl() == 0 || Zapis.WYGLAD.styl() == 4) applyBlur(delta);
        int k = kolorGui();
        akcent = k;
        gestosc = (float) client.getWindow().getScaleFactor() * skala;
        tafla(context, lewo, gora, 420, 210);
        // jasniejszy pasek boczny i linie podzialu
        pole(context, lewo + 1, gora + 1, 87, 208, 9, 0x12FFFFFF);
        context.fill(lewo + 89, gora + 8, lewo + 90, gora + 202, 0x1CFFFFFF);
        context.fill(lewo + 96, gora + 36, lewo + 414, gora + 37, 0x1CFFFFFF);

        if (!zakladkaWyglad) {
            Zapis.Wyglad w = Zapis.WYGLAD;
            kartaModulu(context, 0, "Generatory", "Ramki na", "blokach", w.aktywny, mouseX, mouseY);
            kartaModulu(context, 1, "Niebo", "Własne", "niebo", w.niebo, mouseX, mouseY);
            kartaModulu(context, 2, "Cząstki", "Ozdoby", "wokół ciebie", w.czastki, mouseX, mouseY);
            kartaModulu(context, 3, "Aspect ratio", "Proporcje", "obrazu", w.aspect, mouseX, mouseY);
            kartaModulu(context, 4, "Hit particles", "Cząstki po", "uderzeniu", w.uderzenie, mouseX, mouseY);
            kartaModulu(context, 5, "Item glow", "Wygląd", "przedmiotów", w.przedmioty, mouseX, mouseY);
            kartaModulu(context, 6, "Viewmodel", "Ręka jak", "w CS", w.viewmodel, mouseX, mouseY);
            kartaModulu(context, 7, "Fullbright", "Jasno w", "ciemności", w.fullbright, mouseX, mouseY);
            kartaModulu(context, 8, "AutoSprint", "Sprint bez", "klawisza", w.autoSprint, mouseX, mouseY);
            kartaModulu(context, 9, "Zoom", "Przytrzymaj", "klawisz C", w.zoom, mouseX, mouseY);
            kartaModulu(context, 10, "HUD", "FPS, kordy", "i zbroja", w.hud, mouseX, mouseY);
            kartaModulu(context, 11, "No shake", "Bez bujania", "kamery", w.bezTrzesienia, mouseX, mouseY);
            kartaModulu(context, 12, "No fire", "Bez ognia na", "ekranie", w.bezOgnia, mouseX, mouseY);
            kartaModulu(context, 13, "Keystrokes", "WASD i CPS", "na ekranie", w.klawiszeHud, mouseX, mouseY);
            kartaModulu(context, 14, "Celownik", "Własny", "celownik", w.celownik, mouseX, mouseY);
            kartaModulu(context, 15, "Armor alert", "Ostrzega o", "zbroi", w.alertZbroi, mouseX, mouseY);
            kartaModulu(context, 16, "Low HP", "Czerwone", "brzegi", w.niskieHp, mouseX, mouseY);
            kartaModulu(context, 17, "JumpCircle", "Kółko przy", "skoku", w.skok, mouseX, mouseY);
            kartaModulu(context, 18, "Trail", "Ślad za", "tobą", w.slad, mouseX, mouseY);
            kartaModulu(context, 19, "HitSound", "Dźwięk przy", "uderzeniu", w.dzwiek, mouseX, mouseY);
            kartaModulu(context, 20, "AutoRespawn", "Sam", "odradza", w.respawn, mouseX, mouseY);
            kartaModulu(context, 21, "HitColor", "Kolor ciała", "po ciosie", w.hitColor, mouseX, mouseY);
            if (lista().isEmpty()) {
                napis(context, textRenderer, "Brak wyników", lewo + 98, gora + 50, 0x8D8FA0);
            }
            pole(context, lewo + 306, gora + 9, 108, 19, 6, 0xFF1C1D26);
            rama(context, lewo + 306, gora + 9, 108, 19, 6, 0x22FFFFFF);
            // pasek przewijania
            pole(context, lewo + 416, gora + 46, 5, 138, 2, 0x20FFFFFF);
            pole(context, lewo + 416, gora + 46 + rzad * 138 / rzedy(), 5, 3 * 138 / rzedy(), 2, alfa(0xFF, k));
        }

        if (opcje) {
            int px = ox + przesuniecie();
            tafla(context, px, oy, 164, 208);
            if (panel == 0) {
                karta(context, px + 3, oy + 38, 158, 78);
                karta(context, px + 3, oy + 116, 158, 38);
                karta(context, px + 3, oy + 153, 158, 34);
                wpis(context, px + 6, oy + 22, 152, 14);
                wpis(context, px + 6, oy + 50, 102, 15);
                wpis(context, px + 6, oy + 80, 102, 15);
            }
        }
    }

    private static void wpis(DrawContext c, int x, int y, int w, int h) {
        pole(c, x, y, w, h, 4, 0x80000000);
        rama(c, x, y, w, h, 4, 0x38FFFFFF);
    }

    private final float[] suwaki = new float[22];
    private long ostatniaKlatka;

    private void kartaModulu(DrawContext context, int nr, String nazwa, String opis1, String opis2,
                             boolean wl, int mouseX, int mouseY) {
        if (!widoczny(nr)) return;
        int x = kartaX(nr);
        int y = kartaY(nr);
        int k = kolorGui();
        boolean najechany = naKarcie(nr, mouseX, mouseY);
        pole(context, x, y, 102, 48, 10, wl ? alfa(0xC0, k) : najechany ? 0xFF3A3B48 : 0xFF2A2B36);
        pole(context, x + 1, y + 1, 100, 46, 9, najechany ? 0xFF2A2B37 : 0xFF1C1D26);
        if (wl) pole(context, x + 1, y + 1, 100, 46, 9, alfa(0x26, k));
        napis(context, textRenderer, nazwa, x + 7, y + 9, 0xFFFFFF);

        suwaki[nr] += ((wl ? 1 : 0) - suwaki[nr]) * 0.25f;
        int sx = x + 75;
        int sy = y + 7;
        pole(context, sx, sy, 22, 11, 5, mieszaj(0xFF3A3C50, k, suwaki[nr]));
        pole(context, sx + 2 + Math.round(11 * suwaki[nr]), sy + 2, 7, 7, 3, 0xFFFFFFFF);

        int miejsce = 90;
        if (czekaNaBind == nr || bind(nr) != -1) {
            String klawisz = czekaNaBind == nr ? "..." : textRenderer.trimToWidth(nazwaKlawisza(nr), 30);
            int szer = textRenderer.getWidth(czcionka(klawisz)) + 8;
            pole(context, x + 96 - szer, y + 31, szer, 12, 6, 0x28FFFFFF);
            napis(context, textRenderer, klawisz, x + 100 - szer, y + 33, czekaNaBind == nr ? 0xFFFF55 : 0xCCCCCC);
            miejsce -= szer + 2;
        }
        // opis mniejsza czcionka, przyciety do szerokosci karty
        String opis = opis1 + " " + opis2;
        if (textRenderer.getWidth(czcionka(opis)) * 0.75f > miejsce) {
            while (opis.length() > 1 && textRenderer.getWidth(czcionka(opis + "...")) * 0.75f > miejsce) {
                opis = opis.substring(0, opis.length() - 1);
            }
            opis += "...";
        }
        context.getMatrices().push();
        context.getMatrices().translate(x + 7, y + 34, 0);
        context.getMatrices().scale(0.75f, 0.75f, 1);
        napis(context, textRenderer, opis, 0, 0, 0x9A9DB0);
        context.getMatrices().pop();
    }

    private static int bind(int nr) {
        Zapis.Wyglad w = Zapis.WYGLAD;
        if (nr >= 7) return w.klawisze.getOrDefault(PROSTE[nr - 7], -1);
        if (nr == 4) return w.klawisze.getOrDefault("uderzenie", -1);
        if (nr == 5) return w.klawisze.getOrDefault("przedmioty", -1);
        if (nr == 6) return w.klawisze.getOrDefault("viewmodel", -1);
        return nr == 0 ? w.bind : nr == 1 ? w.bindNiebo : nr == 2 ? w.bindCzastki : w.bindAspect;
    }

    private static void ustawBind(int nr, int kod) {
        Zapis.Wyglad w = Zapis.WYGLAD;
        if (nr >= 7) {
            if (kod == -1) w.klawisze.remove(PROSTE[nr - 7]);
            else w.klawisze.put(PROSTE[nr - 7], kod);
        } else if (nr == 6) {
            if (kod == -1) w.klawisze.remove("viewmodel");
            else w.klawisze.put("viewmodel", kod);
        } else if (nr == 5) {
            if (kod == -1) w.klawisze.remove("przedmioty");
            else w.klawisze.put("przedmioty", kod);
        } else if (nr == 4) {
            if (kod == -1) w.klawisze.remove("uderzenie");
            else w.klawisze.put("uderzenie", kod);
        } else if (nr == 0) w.bind = kod;
        else if (nr == 1) w.bindNiebo = kod;
        else if (nr == 2) w.bindCzastki = kod;
        else w.bindAspect = kod;
    }

    private String nazwaKlawisza(int nr) {
        int kod = bind(nr);
        return kod == -1 ? "brak" : InputUtil.fromKeyCode(kod, 0).getLocalizedText().getString();
    }

    @Override
    public boolean mouseClicked(double x, double y, int button) {
        double mx = x / skala;
        double my = y / skala;
        if (button == 0 && rzedy() > 3 && !zakladkaWyglad && mx >= lewo + 413 && mx <= lewo + 424
                && my >= gora + 46 && my <= gora + 184) {
            ciagnieSuwak = true;
            przesunSuwak(my);
            return true;
        }
        if (button == 2) {
            for (Object widget : children()) {
                String id = widget instanceof Szklany s && s.isMouseOver(mx, my) ? s.bindId
                        : widget instanceof Miniatura m && m.isMouseOver(mx, my) ? "styl:" + m.styl : null;
                if (id == null) continue;
                czekaOpcja = null;
                czekaNaBind = -1;
                if (id.startsWith("kafelek")) czekaNaBind = Integer.parseInt(id.substring(7));
                else czekaOpcja = id;
                clearAndInit();
                return true;
            }
        }
        for (int nr = 7; nr < MODULY.length; nr++) {
            if (!naKarcie(nr, mx, my)) continue;
            if (button == 0) {
                Zapis.przelacz(PROSTE[nr - 7]);
                Zapis.zapiszWyglad();
                if (opcje) clearAndInit();
            } else if (button == 1) {
                int nowy = nr == 21 ? 7 : 100 + nr;
                opcje = !opcje || panel != nowy;
                panel = nowy;
                czekaNaBind = -1;
                startWysuwania = Util.getMeasuringTimeMs();
                clearAndInit();
            } else if (button == 2) {
                czekaNaBind = nr;
            }
            return true;
        }
        if (naKarcie(0, mx, my)) {
            if (button == 0) {
                Zapis.WYGLAD.aktywny = !Zapis.WYGLAD.aktywny;
                Zapis.zapiszWyglad();
            } else if (button == 1) {
                opcje = !opcje || panel != 0;
                panel = 0;
                startWysuwania = Util.getMeasuringTimeMs();
                info = "";
                clearAndInit();
            } else if (button == 2) {
                czekaNaBind = 0;
            }
            return true;
        }
        Zapis.Wyglad w = Zapis.WYGLAD;
        if (naKarcie(3, mx, my)) {
            if (button == 0) {
                w.aspect = !w.aspect;
                Zapis.zapiszWyglad();
                if (opcje) clearAndInit();
            } else if (button == 1) {
                opcje = !opcje || panel != 3;
                panel = 3;
                czekaNaBind = -1;
                startWysuwania = Util.getMeasuringTimeMs();
                clearAndInit();
            } else if (button == 2) {
                czekaNaBind = 3;
            }
            return true;
        }
        if (naKarcie(4, mx, my)) {
            if (button == 0) {
                w.uderzenie = !w.uderzenie;
                Zapis.zapiszWyglad();
                if (opcje) clearAndInit();
            } else if (button == 1) {
                opcje = !opcje || panel != 4;
                panel = 4;
                czekaNaBind = -1;
                startWysuwania = Util.getMeasuringTimeMs();
                clearAndInit();
            } else if (button == 2) {
                czekaNaBind = 4;
            }
            return true;
        }
        if (naKarcie(5, mx, my)) {
            if (button == 0) {
                w.przedmioty = !w.przedmioty;
                Zapis.zapiszWyglad();
                if (opcje) clearAndInit();
            } else if (button == 1) {
                opcje = !opcje || panel != 5;
                panel = 5;
                czekaNaBind = -1;
                startWysuwania = Util.getMeasuringTimeMs();
                clearAndInit();
            } else if (button == 2) {
                czekaNaBind = 5;
            }
            return true;
        }
        if (naKarcie(6, mx, my)) {
            if (button == 0) {
                w.viewmodel = !w.viewmodel;
                Zapis.zapiszWyglad();
                if (opcje) clearAndInit();
            } else if (button == 1) {
                opcje = !opcje || panel != 6;
                panel = 6;
                czekaNaBind = -1;
                startWysuwania = Util.getMeasuringTimeMs();
                clearAndInit();
            } else if (button == 2) {
                czekaNaBind = 6;
            }
            return true;
        }
        boolean naNiebie = naKarcie(1, mx, my);
        boolean naCzastkach = naKarcie(2, mx, my);
        if ((naNiebie || naCzastkach) && button == 1) {
            int nowy = naNiebie ? 1 : 2;
            opcje = !opcje || panel != nowy;
            panel = nowy;
            czekaNaBind = -1;
            startWysuwania = Util.getMeasuringTimeMs();
            clearAndInit();
            return true;
        }
        if ((naNiebie || naCzastkach) && button == 2) {
            czekaNaBind = naNiebie ? 1 : 2;
            return true;
        }
        if ((naNiebie || naCzastkach) && button == 0) {
            if (naNiebie) w.niebo = !w.niebo;
            else w.czastki = !w.czastki;
            Zapis.zapiszWyglad();
            if (opcje) clearAndInit();
            return true;
        }
        return super.mouseClicked(mx, my, button);
    }

    private void przesunSuwak(double my) {
        int nowy = (int) Math.round((my - gora - 46) / 138.0 * rzedy() - 1.5);
        rzad = Math.max(0, Math.min(rzedy() - 3, nowy));
    }

    @Override
    public boolean mouseScrolled(double x, double y, double poziomo, double pionowo) {
        double mx = x / skala;
        double my = y / skala;
        if (!zakladkaWyglad && pionowo != 0 && (!opcje || mx < ox)) {
            rzad = Math.max(0, Math.min(rzedy() - 3, rzad - (int) Math.signum(pionowo)));
            return true;
        }
        return super.mouseScrolled(mx, my, poziomo, pionowo);
    }

    @Override
    public boolean mouseReleased(double x, double y, int button) {
        ciagnieSuwak = false;
        boolean wynik = super.mouseReleased(x / skala, y / skala, button);
        // wielkosc zmieniamy dopiero teraz, zeby suwak nie uciekal spod myszy
        if (nowaSkala != null) {
            Zapis.WYGLAD.skala = nowaSkala;
            nowaSkala = null;
            Zapis.zapiszWyglad();
            clearAndInit();
        }
        return wynik;
    }

    @Override
    public boolean mouseDragged(double x, double y, int button, double dx, double dy) {
        if (ciagnieSuwak) {
            przesunSuwak(y / skala);
            return true;
        }
        return super.mouseDragged(x / skala, y / skala, button, dx / skala, dy / skala);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (czekaOpcja != null) {
            if (keyCode == GLFW.GLFW_KEY_ESCAPE || keyCode == GLFW.GLFW_KEY_DELETE) {
                Zapis.WYGLAD.klawisze.remove(czekaOpcja);
            } else if (keyCode != GLFW.GLFW_KEY_UNKNOWN && !GeneratoryMod.otworz.matchesKey(keyCode, scanCode)) {
                Zapis.WYGLAD.klawisze.put(czekaOpcja, keyCode);
            }
            czekaOpcja = null;
            Zapis.zapiszWyglad();
            clearAndInit();
            return true;
        }
        if (czekaNaBind != -1) {
            if (keyCode == GLFW.GLFW_KEY_ESCAPE || keyCode == GLFW.GLFW_KEY_DELETE) {
                ustawBind(czekaNaBind, -1);
            } else if (keyCode != GLFW.GLFW_KEY_UNKNOWN && !GeneratoryMod.otworz.matchesKey(keyCode, scanCode)) {
                ustawBind(czekaNaBind, keyCode);
            }
            czekaNaBind = -1;
            Zapis.zapiszWyglad();
            return true;
        }
        // prawy shift zamyka menu, chyba ze piszesz w polu
        if (GeneratoryMod.otworz.matchesKey(keyCode, scanCode) && !(getFocused() instanceof TextFieldWidget)) {
            close();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        if (opcje) {
            int o = przesuniecie();
            for (int i = 0; i < wysuwane.size(); i++) wysuwane.get(i).setX(bazoweX.get(i) + o);
        }
        if (startMenu == 0) startMenu = Util.getMeasuringTimeMs();
        float t = Math.min(1f, (Util.getMeasuringTimeMs() - startMenu) / 180f);
        float zoom = 0.9f + 0.1f * (1 - (1 - t) * (1 - t));
        context.getMatrices().push();
        context.getMatrices().translate(width / 2f * (1 - zoom), height / 2f * (1 - zoom), 0);
        context.getMatrices().scale(skala * zoom, skala * zoom, 1);
        super.render(context, (int) (mouseX / skala), (int) (mouseY / skala), delta);

        pole(context, lewo + 8, gora + 9, 17, 17, 8, akcent);
        srodek(context, textRenderer, "K", lewo + 17, gora + 14, 0xFFFFFF);
        napis(context, textRenderer, "KVXCvis", lewo + 30, gora + 14, 0xFFFFFF);
        napis(context, textRenderer, "FUNKCJE", lewo + 12, gora + 30, 0x6E7084);
        napis(context, textRenderer, "INNE", lewo + 12, gora + 117, 0x6E7084);
        if (client != null && client.player != null) {
            napis(context, textRenderer, textRenderer.trimToWidth(
                    client.player.getName().getString(), 74), lewo + 12, gora + 192, 0xFBBF24);
        }
        napis(context, textRenderer, zakladkaWyglad ? "Wygląd" : KATEGORIE[kategoria],
                lewo + 98, gora + 10, 0xFFFFFF);
        napis(context, textRenderer,
                zakladkaWyglad ? "kolor, skala i tło" : "LPM włącz • PPM opcje • scroll bind",
                lewo + 98, gora + 23, 0x8D8FA0);
        if (czekaOpcja != null || czekaNaBind != -1) {
            napis(context, textRenderer, "Naciśnij klawisz (Esc usuwa)", lewo + 98, gora + 201, 0xFFFF55);
        } else if (!zakladkaWyglad) {
            napis(context, textRenderer, "PPM = opcje, scroll = bind", lewo + 98, gora + 201, 0x8D8690);
        }
        if (zakladkaWyglad) rysujWyglad(context);
        if (opcje) {
            int px = ox + przesuniecie();
            if (panel == 1) {
                napis(context, textRenderer, "NIEBO", px + 8, oy + 8, kolorGui());
                if (stronaNieba == 1) {
                    napis(context, textRenderer, "Gwiazdy i krycie", px + 8, oy + 22, 0x9AA7B8);
                }
                if (stronaNieba == 2) {
                    napis(context, textRenderer, "Obiekty (można kilka)", px + 8, oy + 22, 0x9AA7B8);
                    napis(context, textRenderer, "Kolor gwiazd", px + 8, oy + 138, 0x9AA7B8);
                    for (int i = 0; i < KOLORY_GWIAZD.length; i++) {
                        pole(context, px + 9 + i * 19, oy + 152, 13, 12, 3, 0xFF000000 | KOLORY_GWIAZD[i]);
                    }
                }
            } else if (panel == 3) {
                napis(context, textRenderer, "ASPECT RATIO", px + 8, oy + 8, kolorGui());
                napis(context, textRenderer, "<1 szerzej, >1 węziej", px + 5, oy + 26, 0x9AA7B8);
            } else if (panel == 6) {
                napis(context, textRenderer, "VIEWMODEL", px + 8, oy + 8, kolorGui());
            } else if (panel == 5) {
                napis(context, textRenderer, "ITEM GLOW", px + 8, oy + 8, kolorGui());
                napis(context, textRenderer, "Kolor", px + 8, oy + 90, 0x9AA7B8);
                for (int i = 0; i < KOLORY.length; i++) {
                    pole(context, px + 9 + i * 19, oy + 102, 13, 12, 3, 0xFF000000 | KOLORY[i]);
                }
            } else if (panel >= 100) {
                napis(context, textRenderer, MODULY[panel - 100], px + 8, oy + 8, kolorGui());
            } else if (panel == 7) {
                napis(context, textRenderer, "HIT COLOR", px + 8, oy + 8, kolorGui());
                napis(context, textRenderer, "Kolor ciała", px + 8, oy + 26, 0x9AA7B8);
                for (int i = 0; i < KOLORY.length; i++) {
                    pole(context, px + 9 + i * 19, oy + 40, 13, 12, 3, 0xFF000000 | KOLORY[i]);
                }
            } else if (panel == 4) {
                napis(context, textRenderer, "HIT PARTICLES", px + 8, oy + 8, kolorGui());
                napis(context, textRenderer, "Kształt", px + 8, oy + 22, 0x9AA7B8);
                napis(context, textRenderer, "Kolor", px + 8, oy + 70, 0x9AA7B8);
                for (int i = 0; i < KOLORY.length; i++) {
                    pole(context, px + 9 + i * 19, oy + 82, 13, 12, 3, 0xFF000000 | KOLORY[i]);
                }
            } else if (panel == 2) {
                napis(context, textRenderer, "CZĄSTKI", px + 8, oy + 8, kolorGui());
                napis(context, textRenderer, "Kształt", px + 8, oy + 22, 0x9AA7B8);
                napis(context, textRenderer, "Kolor", px + 8, oy + 70, 0x9AA7B8);
                for (int i = 0; i < KOLORY.length; i++) {
                    pole(context, px + 9 + i * 19, oy + 82, 13, 12, 3, 0xFF000000 | KOLORY[i]);
                }
            } else {
                rysujOpcje(context, px);
            }
        }
        context.getMatrices().pop();
    }

    private void rysujWyglad(DrawContext context) {
        int x = lewo + 100;
        napis(context, textRenderer, "Kolor GUI", x, gora + 40, 0xDDDDDD);
        for (int i = 0; i < KOLORY.length; i++) {
            pole(context, x + 3 + i * 19, gora + 55, 11, 9, 3, 0xFF000000 | KOLORY[i]);
        }
        // probka wlasnego koloru
        pole(context, x + 156, gora + 70, 94, 43, 6, kolorGui());

        // podglad wielkosci: male okno rosnace razem z suwakiem
        int procent = nowaSkala != null ? nowaSkala : Zapis.WYGLAD.skala;
        int szer = 94 * procent / 150;
        int wys = 48 * procent / 150;
        int px = x + 156 + (94 - szer) / 2;
        int py = gora + 118 + (48 - wys) / 2;
        pole(context, px, py, szer, wys, 4, 0xF0201C24);
        pole(context, px, py, szer / 4, wys, 4, 0x30FFFFFF);
        rama(context, px, py, szer, wys, 4, kolorGui());
        for (int i = 0; i < 3; i++) {
            pole(context, px + szer / 4 + 3 + i * (szer * 7 / 30), py + wys / 3, szer / 5, wys / 2, 2, 0x70000000 | (kolorGui() & 0xFFFFFF));
        }
        napis(context, textRenderer, "Tło GUI", x, gora + 160, 0xDDDDDD);
    }

    private void rysujOpcje(DrawContext context, int x) {
        String numer = aktualny() == null ? "brak" : (wybrany + 1) + " / " + Zapis.LISTA.size();
        srodek(context, textRenderer, numer, x + 56, oy + 7, 0xFFFFFF);
        napis(context, textRenderer, "Róg 1 (x y z)", x + 6, oy + 40, 0xAAAAAA);
        napis(context, textRenderer, "Róg 2 (x y z)", x + 6, oy + 70, 0xAAAAAA);
        napis(context, textRenderer, "Kolor ramek", x + 6, oy + 155, 0xAAAAAA);
        for (int i = 0; i < KOLORY.length; i++) {
            int sx = x + 7 + i * 19;
            pole(context, sx + 2, oy + 168, 13, 13, 3, 0xFF000000 | KOLORY[i]);
            if (kolorAktualny() == (0xFF000000 | KOLORY[i])) {
                poswiata(context, sx, oy + 166, 17, 17, 4, KOLORY[i], 3);
                rama(context, sx, oy + 166, 17, 17, 4, 0xFFFFFFFF);
            }
        }
        napis(context, textRenderer, info, x + 6, oy + 191, 0xFFFF55);
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    /** Pozycja w menu bocznym: podswietlona tylko gdy wybrana lub najechana. */
    private static class Boczny extends ButtonWidget {
        private final BooleanSupplier wybrany;

        Boczny(int x, int y, int szer, int wys, Text tekst, PressAction akcja, BooleanSupplier wybrany) {
            super(x, y, szer, wys, tekst, akcja, DEFAULT_NARRATION_SUPPLIER);
            this.wybrany = wybrany;
        }

        @Override
        protected void renderWidget(DrawContext context, int mouseX, int mouseY, float delta) {
            boolean zaznaczony = wybrany.getAsBoolean();
            if (zaznaczony || isHovered()) {
                pole(context, getX(), getY(), getWidth(), getHeight(), 6,
                        zaznaczony ? alfa(0x50, akcent) : 0x18FFFFFF);
            }
            if (zaznaczony) pole(context, getX() - 2, getY() + 4, 3, getHeight() - 8, 1, akcent);
            pole(context, getX() + 5, getY() + 3, 11, 11, 5, zaznaczony ? akcent : 0x22FFFFFF);
            pole(context, getX() + 9, getY() + 7, 3, 3, 1, 0xFFFFFFFF);
            napis(context, MinecraftClient.getInstance().textRenderer, getMessage(),
                    getX() + 21, getY() + 5, zaznaczony ? 0xFFFFFF : 0xB4B7C9);
        }
    }

    /** Zaokraglony suwak. */
    private abstract static class Gladki extends SliderWidget {
        Gladki(int x, int y, int szer, int wys, Text tekst, double wartosc) {
            super(x, y, szer, wys, tekst, wartosc);
        }

        @Override
        public void renderWidget(DrawContext context, int mouseX, int mouseY, float delta) {
            int x = getX(), y = getY(), w = getWidth(), h = getHeight();
            pole(context, x, y, w, h, h / 2, 0xFF262735);
            int dl = h + (int) Math.round(value * (w - h));
            pole(context, x, y, dl, h, h / 2, alfa(0x90, akcent));
            pole(context, x + dl - h + 2, y + 2, h - 4, h - 4, (h - 4) / 2, 0xFFFFFFFF);
            srodek(context, MinecraftClient.getInstance().textRenderer, getMessage(), x + w / 2, y + (h - 8) / 2, 0xFFFFFF);
        }
    }

    /** Suwak aspect ratio od 0.50 do 5.00, co 0.05. */
    private static class Proporcje extends Gladki {
        Proporcje(int x, int y, int szer, int wys) {
            super(x, y, szer, wys, Text.empty(), (Zapis.WYGLAD.proporcje - 0.5) / 4.5);
            updateMessage();
        }

        private float liczba() {
            return Math.round((0.5 + value * 4.5) * 20) / 20f;
        }

        @Override
        protected void updateMessage() {
            setMessage(Text.literal(String.format(java.util.Locale.ROOT, "%.2f", liczba())));
        }

        @Override
        protected void applyValue() {
            Zapis.WYGLAD.proporcje = liczba();
            Zapis.zapiszWyglad();
        }
    }

    /** Suwak z nazwa i wartoscia, co 0.05. */
    private static class Suwak extends Gladki {
        private final String nazwa;
        private final float min;
        private final float max;
        private final Consumer<Float> zmiana;

        Suwak(int x, int y, String nazwa, float min, float max, float teraz, Consumer<Float> zmiana) {
            super(x, y, 150, 20, Text.empty(), Math.max(0, Math.min(1, (teraz - min) / (max - min))));
            this.nazwa = nazwa;
            this.min = min;
            this.max = max;
            this.zmiana = zmiana;
            updateMessage();
        }

        private float liczba() {
            return Math.round((min + value * (max - min)) * 20) / 20f;
        }

        @Override
        protected void updateMessage() {
            // wolane tez z konstruktora klasy bazowej, zanim pola sa ustawione
            if (nazwa == null) return;
            setMessage(Text.literal(nazwa + ": " + String.format(java.util.Locale.ROOT, "%.2f", liczba())));
        }

        @Override
        protected void applyValue() {
            zmiana.accept(liczba());
            Zapis.zapiszWyglad();
        }
    }

    /** Niski suwak 0..1 z nazwa. */
    private static class Pasek extends Gladki {
        private final String nazwa;
        private final Consumer<Float> zmiana;

        Pasek(int x, int y, String nazwa, float teraz, Consumer<Float> zmiana) {
            super(x, y, 150, 13, Text.empty(), Math.max(0, Math.min(1, teraz)));
            this.nazwa = nazwa;
            this.zmiana = zmiana;
            updateMessage();
        }

        @Override
        protected void updateMessage() {
            if (nazwa == null) return;
            setMessage(Text.literal(nazwa + ": " + Math.round(value * 100) + "%"));
        }

        @Override
        protected void applyValue() {
            zmiana.accept((float) value);
            Zapis.zapiszWyglad();
        }
    }

    /** Kafelek nieba: duzy animowany podglad z nazwa na dole. */
    private static class Miniatura extends ButtonWidget {
        private static final int SZER = 75;
        private static final int WYS = 22;
        private final int styl;
        // liczone raz na styl: ostry, nieruchomy obrazek 1 punkt = 1 piksel GUI
        private static final int[][][] GOTOWE = new int[Niebo.NAZWY.length][][];

        Miniatura(int x, int y, int styl, PressAction akcja) {
            super(x, y, 75, 22, Text.literal(Niebo.NAZWY[styl]), akcja, DEFAULT_NARRATION_SUPPLIER);
            this.styl = styl;
        }

        /** Rozjasnia i nasyca kolor, zeby podglad byl czytelny. */
        private static int wyraznie(int k) {
            int r = k >> 16 & 255, g = k >> 8 & 255, b = k & 255;
            int szary = (r + g + b) / 3;
            return 0xFF000000 | kanal(r, szary) << 16 | kanal(g, szary) << 8 | kanal(b, szary);
        }

        private static int kanal(int v, int szary) {
            return Math.max(0, Math.min(255, (int) (((szary + (v - szary) * 1.3) * 1.45 - 70) * 1.3) + 75));
        }

        private int[][] obraz() {
            if (GOTOWE[styl] != null) return GOTOWE[styl];
            int[][] barwy = new int[SZER][WYS];
            double t = 3;
            for (int i = 0; i < SZER; i++) {
                for (int j = 0; j < WYS; j++) {
                    double f = i * 0.023;
                    double a = (WYS - 1 - j) * 0.041;
                    int k = styl == 0 ? (j < 14 ? 0x5C8EE0 : 0x8DB4F0)
                            : Niebo.kolor(styl, Math.cos(a) * Math.cos(f), Math.sin(a), Math.cos(a) * Math.sin(f), t);
                    if (styl == 7 && (i % 15 == 0 || j == 14)) k = 0x30E0FF;
                    barwy[i][j] = wyraznie(k);
                }
            }
            return GOTOWE[styl] = barwy;
        }

        private Text podpis() {
            Integer kod = Zapis.WYGLAD.klawisze.get("styl:" + styl);
            return kod == null ? getMessage()
                    : Text.literal(getMessage().getString() + " [" + nazwa(kod) + "]");
        }

        @Override
        protected void renderWidget(DrawContext context, int mouseX, int mouseY, float delta) {
            int x = getX();
            int y = getY();
            boolean zaznaczony = Zapis.WYGLAD.stylNieba == styl;
            int[][] barwy = obraz();
            for (int i = 0; i < SZER; i++) {
                for (int j = 0; j < WYS; j++) {
                    int dx = Math.max(0, 5 - Math.min(i, SZER - 1 - i)), dy = Math.max(0, 5 - Math.min(j, WYS - 1 - j));
                    if (dx * dx + dy * dy > 26) continue;
                    context.fill(x + i, y + j, x + i + 1, y + j + 1, barwy[i][j]);
                }
            }
            pole(context, x, y + 12, 75, 10, 5, 0xB0000000);
            srodek(context, MinecraftClient.getInstance().textRenderer, podpis(),
                    x + 37, y + 14, 0xFFFFFF);
            if (zaznaczony) {
                rama(context, x - 1, y - 1, 77, 24, 6, akcent);
                rama(context, x, y, 75, 22, 5, 0xFFFFFFFF);
            } else if (isHovered()) {
                rama(context, x, y, 75, 22, 5, 0xC0FFFFFF);
            }
        }
    }

    /** Przycisk z obrazkiem wzoru czastki. */
    private static class Ikona extends Szklany {
        private static final String[][] OBRAZKI = {
            {".........", ".#######.", ".#######.", ".#######.", ".#######.", ".#######.", ".#######.", ".#######.", "........."},
            {"...###...", ".#######.", ".#######.", "#########", "#########", "#########", ".#######.", ".#######.", "...###..."},
            {"....#....", "..#####..", "#########", "#########", "#########", "#########", "#########", "..#####..", "....#...."},
            {"....#....", "....#....", "...###...", "#########", ".#######.", "..#####..", "..#####..", ".###.###.", ".#.....#."},
            {".........", ".##...##.", "####.####", "#########", "#########", ".#######.", "..#####..", "...###...", "....#...."},
            {"....#....", "....#....", "...###...", "..#####..", "#########", "..#####..", "...###...", "....#....", "....#...."},
            {"....#....", ".#.###.#.", "..#.#.#..", ".#.###.#.", "#########", ".#.###.#.", "..#.#.#..", ".#.###.#.", "....#...."},
            {"...###...", "...###...", ".#..#..#.", "###.#.###", "####.####", "..##.##..", ".###.###.", ".##...##.", "........."},
            {"..#####..", ".##...##.", "##.....##", "#.......#", "#.......#", "#.......#", "##.....##", ".##...##.", "..#####.."},
            {"....###..", "..###....", ".###.....", ".###.....", ".###.....", ".###.....", ".####....", "..####...", "....###.."}};
        private final int wzor;

        Ikona(int x, int y, int wzor, PressAction akcja, BooleanSupplier wybrany) {
            super(x, y, 28, 16, Text.empty(), akcja, wybrany);
            this.wzor = wzor;
        }

        @Override
        protected void renderWidget(DrawContext context, int mouseX, int mouseY, float delta) {
            super.renderWidget(context, mouseX, mouseY, delta);
            // przy zbindowanym klawiszu zamiast obrazka jest jego nazwa
            if (!getMessage().getString().isEmpty()) return;
            int x = getX() + (getWidth() - 9) / 2, y = getY() + (getHeight() - 9) / 2;
            for (int i = 0; i < 9; i++) {
                for (int j = 0; j < 9; j++) {
                    if (OBRAZKI[wzor][i].charAt(j) == '#') context.fill(x + j, y + i, x + j + 1, y + i + 1, 0xFFFFFFFF);
                }
            }
        }
    }

    /** Przycisk w szklanym stylu. */
    private static class Szklany extends ButtonWidget {
        private final BooleanSupplier wybrany;
        String bindId;

        Szklany(int x, int y, int szer, int wys, Text tekst, PressAction akcja) {
            this(x, y, szer, wys, tekst, akcja, () -> false);
        }

        Szklany(int x, int y, int szer, int wys, Text tekst, PressAction akcja, BooleanSupplier wybrany) {
            super(x, y, szer, wys, tekst, akcja, DEFAULT_NARRATION_SUPPLIER);
            this.wybrany = wybrany;
        }

        @Override
        protected void renderWidget(DrawContext context, int mouseX, int mouseY, float delta) {
            boolean zaznaczony = wybrany.getAsBoolean();
            int x = getX();
            int y = getY();
            int w = getWidth();
            int h = getHeight();
            if (isHovered()) poswiata(context, x, y, w, h, h / 2, akcent, 2);
            int tlo = zaznaczony ? alfa(0x55, akcent) : isHovered() ? 0x34FFFFFF : 0x18FFFFFF;
            pole(context, x, y, w, h, h / 2, tlo);
            rama(context, x, y, w, h, h / 2, zaznaczony || isHovered() ? akcent : 0x2CFFFFFF);
            srodek(context, MinecraftClient.getInstance().textRenderer,
                    getMessage(), x + w / 2, y + (h - 8) / 2,
                    zaznaczony || isHovered() ? 0xFFFFFF : 0xD5DCE8);
        }
    }
}
