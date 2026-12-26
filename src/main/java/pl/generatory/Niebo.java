package pl.generatory;

/** Wzory nieba: kolor dla kierunku (x, y, z) i czasu w sekundach. Styl 0 = zwykle niebo gry. */
public class Niebo {
    public static final String[] NAZWY = {"Zwykłe", "Plazma", "Tęcza", "Pustka", "Mgławica", "Zorza",
            "Fale", "Cyber", "Galaktyka", "Zachód", "Ogień", "Burza"};

    private static double hash(int x, int y, int z) {
        int h = x * 374761393 + y * 668265263 + z * 1274126177;
        h = (h ^ (h >>> 13)) * 1103515245;
        return ((h ^ (h >>> 16)) & 0xFFFF) / 65535.0;
    }

    private static double mix(double a, double b, double t) {
        return a + (b - a) * t;
    }

    private static double szum(double x, double y, double z) {
        int i = (int) Math.floor(x), j = (int) Math.floor(y), k = (int) Math.floor(z);
        double u = x - i, v = y - j, w = z - k;
        u = u * u * (3 - 2 * u);
        v = v * v * (3 - 2 * v);
        w = w * w * (3 - 2 * w);
        return mix(mix(mix(hash(i, j, k), hash(i + 1, j, k), u), mix(hash(i, j + 1, k), hash(i + 1, j + 1, k), u), v),
                mix(mix(hash(i, j, k + 1), hash(i + 1, j, k + 1), u),
                        mix(hash(i, j + 1, k + 1), hash(i + 1, j + 1, k + 1), u), v), w);
    }

    private static double chmury(double x, double y, double z) {
        return szum(x, y, z) * 0.57 + szum(x * 2.1, y * 2.1, z * 2.1) * 0.29 + szum(x * 4.3, y * 4.3, z * 4.3) * 0.14;
    }

    private static int przejscie(int a, int b, double t) {
        t = Math.max(0, Math.min(1, t));
        int r = (int) mix(a >> 16 & 255, b >> 16 & 255, t);
        int g = (int) mix(a >> 8 & 255, b >> 8 & 255, t);
        int n = (int) mix(a & 255, b & 255, t);
        return r << 16 | g << 8 | n;
    }

    /** Zwraca kolor 0xRRGGBB. */
    public static int kolor(int styl, double x, double y, double z, double t) {
        double p = t * 0.08;
        double n = chmury(x * 2.5 + p, y * 2.5, z * 2.5 - p);
        double n2 = chmury(x * 2.5 - p + 7, y * 2.5 + p, z * 2.5 + 3);
        return switch (styl) {
            case 1 -> przejscie(przejscie(0x06121F, 0x14506A, (n - 0.35) * 3), 0x9AB8F0, (n2 - 0.6) * 4);
            case 2 -> {
                double h = n * 14 + t * 0.2;
                int c = (int) (127 + 120 * Math.sin(h)) << 16 | (int) (127 + 120 * Math.sin(h + 2.1)) << 8
                        | (int) (127 + 120 * Math.sin(h + 4.2));
                yield przejscie(0x0A0410, c, (n2 - 0.3) * 1.8);
            }
            case 3 -> przejscie(0x030108, 0x7A4CFF, 1 - Math.abs(n - 0.5) * 14);
            case 4 -> przejscie(przejscie(0x070A22, 0x7A1C66, (n - 0.4) * 3.5), 0x128C8C, (n2 - 0.5) * 3.5);
            case 5 -> {
                double fala = 0.35 + (chmury(x * 2 + p, 0, z * 2 - p) - 0.5) * 0.7;
                double moc = Math.max(0, 1 - Math.abs(y - fala) * 4) * (0.5 + n2);
                yield przejscie(przejscie(0x03101C, 0x1FD6A0, moc), 0x7048C0, (y - fala) * 3 * moc);
            }
            case 6 -> {
                double s = Math.sin(Math.atan2(z, x) * 14 + (chmury(x * 3, y * 4 - t * 0.3, z * 3) - 0.5) * 9);
                yield przejscie(przejscie(0x020A10, 0x2AA8C8, (Math.abs(s) - 0.7) * 3.3), 0xE8FFFF,
                        (Math.abs(s) - 0.93) * 15);
            }
            case 7 -> przejscie(0x070414, 0xC0307A, 1 - Math.abs(y) * 4);
            case 8 -> {
                double pas = Math.max(0, 1 - Math.abs(y - x * 0.6 - 0.25) * 2.2);
                int c = przejscie(0x020105, 0x6A3C9A, pas * (n - 0.25) * 2.4);
                yield przejscie(c, 0xF0D8E8, pas * (n2 - 0.55) * 4);
            }
            case 9 -> {
                double w = Math.max(0, y);
                int c = w < 0.2 ? przejscie(0xFFB25A, 0xD8507A, w * 5) : przejscie(0xD8507A, 0x1C1A50, (w - 0.2) * 2);
                yield przejscie(c, 0x8A3A6A, (chmury(x * 3 + p, y * 10, z * 3) - 0.55) * 4);
            }
            case 10 -> {
                double f = chmury(x * 3, y * 3 - t * 0.35, z * 3);
                yield przejscie(przejscie(0x0C0200, 0xE85A00, (f - 0.4) * 4), 0xFFF0A0, (f - 0.62) * 6);
            }
            default -> {
                double faza = t % 7;
                double blysk = faza < 0.35 ? Math.abs(Math.sin(faza * 27)) * Math.max(0, n2 - 0.4) * 2 : 0;
                yield przejscie(przejscie(0x0A0C14, 0x59627A, (n - 0.35) * 2.8), 0xE8ECFF, blysk);
            }
        };
    }
}
