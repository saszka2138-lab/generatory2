package pl.generatory;

/** Opcje modulow pod prawym przyciskiem: klucz, nazwa, kolejne wartosci. */
public class Opcje {
    private static final String[] KOLOR = {"kolor", "Kolor", "jak menu", "niebieski", "różowy", "zielony",
            "czerwony", "żółty", "biały", "tęcza"};
    private static final int[] BARWY = {0, 0x5599FF, 0xFF55CC, 0x55FF88, 0xFF5555, 0xFFDD55, 0xFFFFFF};

    private static String[] kolor(String klucz) {
        String[] k = KOLOR.clone();
        k[0] = klucz;
        return k;
    }

    /** Indeks to numer modulu minus 7. */
    public static final String[][][] LISTA = {
        {{"fb.tryb", "Działa", "zawsze", "pod ziemią"}},
        {{"as.woda", "W wodzie", "tak", "nie"}, {"as.napis", "Napis", "nie", "tak"}},
        {{"zoom.moc", "Przybliżenie", "4x", "6x", "8x", "2x"}, {"zoom.tryb", "Tryb", "trzymaj C", "przełącz C"}},
        {{"hud.fps", "FPS", "tak", "nie"}, {"hud.xyz", "Koordynaty", "tak", "nie"},
            {"hud.zbroja", "Zbroja", "tak", "nie"}, {"hud.tlo", "Tło", "tak", "nie"}},
        {{"ns.bujanie", "Blokuj bujanie", "tak", "nie"}, {"ns.wstrzas", "Blokuj wstrząs", "tak", "nie"}},
        {{"ogien", "Płomienie", "ukryte", "obniżone"}},
        {{"ks.rog", "Pozycja", "prawa góra", "prawy dół", "lewy dół"}, {"ks.cps", "CPS", "tak", "nie"},
            kolor("ks.kolor")},
        {{"cel.rozmiar", "Długość", "4", "6", "2"}, {"cel.odstep", "Odstęp", "2", "3", "1"},
            {"cel.kropka", "Kropka", "nie", "tak"}, kolor("cel.kolor")},
        {{"al.prog", "Próg", "10%", "20%", "30%"}, {"al.dzwiek", "Dźwięk", "nie", "tak"}},
        {{"hp.prog", "Próg", "3 serca", "4 serca", "5 serc"}, {"hp.moc", "Siła", "średnia", "mocna", "słaba"}},
        {kolor("jc.kolor"), {"jc.promien", "Promień", "średni", "duży", "mały"},
            {"jc.czas", "Czas", "normalny", "długi", "krótki"}, {"jc.styl", "Styl", "poświata", "podwójny", "cienki"}},
        {kolor("tr.kolor"), {"tr.dlugosc", "Długość", "średnia", "długa", "krótka"},
            {"tr.styl", "Styl", "wstęga", "linia u stóp", "wysoka"}},
        {{"hs.typ", "Dźwięk", "orb", "dzwonek", "pling"}, {"hs.glos", "Głośność", "średnia", "duża", "mała"}},
        {{"rs.czas", "Opóźnienie", "od razu", "1 s", "3 s"}, {"rs.kordy", "Kordy śmierci", "nie", "tak"}},
    };

    public static int o(String klucz) {
        return Zapis.WYGLAD.opcje.getOrDefault(klucz, 0);
    }

    /** Kolor 0xRRGGBB wedlug wybranej opcji. */
    public static int barwa(String klucz) {
        int i = o(klucz);
        if (i == 7) {
            return java.awt.Color.HSBtoRGB(System.currentTimeMillis() % 3000 / 3000f, 0.7f, 1f) & 0xFFFFFF;
        }
        return i <= 0 || i >= BARWY.length ? Zapis.WYGLAD.kolor & 0xFFFFFF : BARWY[i];
    }
}
