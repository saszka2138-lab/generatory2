package pl.generatory;

import net.minecraft.client.render.VertexConsumer;
import net.minecraft.util.math.MathHelper;

/** Przemalowuje wierzcholki przedmiotu: kolor, matowosc i przezroczystosc. */
public class Przedmioty implements VertexConsumer {
    /** Pochlania polysk zaklecia przy matowych przedmiotach. */
    public static final VertexConsumer NIC = new VertexConsumer() {
        @Override public VertexConsumer vertex(float x, float y, float z) { return this; }
        @Override public VertexConsumer color(int r, int g, int b, int a) { return this; }
        @Override public VertexConsumer texture(float u, float v) { return this; }
        @Override public VertexConsumer overlay(int u, int v) { return this; }
        @Override public VertexConsumer light(int u, int v) { return this; }
        @Override public VertexConsumer normal(float x, float y, float z) { return this; }
    };

    /** Wierzcholki ostatniego przedmiotu: x, y, z, u, v, nx, ny, nz. */
    public static final java.util.List<float[]> POSWIATA = new java.util.ArrayList<>();

    private final float[] punkt = new float[8];
    private final VertexConsumer cel;

    public Przedmioty(VertexConsumer cel) {
        this.cel = cel;
    }

    /** Dorysowuje kolorowa, swiecaca warstwe na przedmiocie. */
    public static void swiec(VertexConsumer cel) {
        if (POSWIATA.isEmpty()) return;
        Zapis.Wyglad w = Zapis.WYGLAD;
        // mienienie: fala koloru przesuwa sie po przedmiocie
        float czas = System.currentTimeMillis() % 2000 / 2000f;
        float moc = Math.max(1, Math.min(3, w.mocSwiecenia)) * 0.22f * w.kryciePrzedmiotow / 100f;
        int wybrany = w.kolorPrzedmiotow;
        for (float[] p : POSWIATA) {
            float faza = czas + (p[0] + p[1]) * 1.5f;
            faza -= (float) Math.floor(faza);
            int k;
            float jasnosc = moc;
            if (wybrany == 0xFFFFFF) {
                k = MathHelper.hsvToRgb(faza, 0.8f, 1f); // bez koloru = tecza
            } else {
                k = wybrany;
                jasnosc *= 0.35f + 0.65f * (0.5f + 0.5f * (float) Math.sin(faza * 2 * Math.PI));
            }
            int r = (int) ((k >> 16 & 255) * jasnosc), g = (int) ((k >> 8 & 255) * jasnosc), b = (int) ((k & 255) * jasnosc);
            cel.vertex(p[0], p[1], p[2])
                    .color(r, g, b, 255)
                    .texture(p[3], p[4])
                    .overlay(0, 10)
                    .light(240, 240)
                    .normal(p[5], p[6], p[7]);
        }
    }

    @Override
    public VertexConsumer vertex(float x, float y, float z) {
        punkt[0] = x;
        punkt[1] = y;
        punkt[2] = z;
        cel.vertex(x, y, z);
        return this;
    }

    @Override
    public VertexConsumer color(int r, int g, int b, int a) {
        Zapis.Wyglad w = Zapis.WYGLAD;
        r = r * (w.kolorPrzedmiotow >> 16 & 255) / 255;
        g = g * (w.kolorPrzedmiotow >> 8 & 255) / 255;
        b = b * (w.kolorPrzedmiotow & 255) / 255;
        if (w.matowePrzedmioty) {
            // przygaszone, mniej nasycone kolory
            int szary = (r + g + b) / 3;
            r = (r + szary) * 2 / 5;
            g = (g + szary) * 2 / 5;
            b = (b + szary) * 2 / 5;
        }
        cel.color(r, g, b, a * Math.max(10, Math.min(100, w.kryciePrzedmiotow)) / 100);
        return this;
    }

    @Override
    public VertexConsumer texture(float u, float v) {
        punkt[3] = u;
        punkt[4] = v;
        cel.texture(u, v);
        return this;
    }

    @Override
    public VertexConsumer overlay(int u, int v) {
        cel.overlay(u, v);
        return this;
    }

    @Override
    public VertexConsumer light(int u, int v) {
        cel.light(u, v);
        return this;
    }

    @Override
    public VertexConsumer normal(float x, float y, float z) {
        punkt[5] = x;
        punkt[6] = y;
        punkt[7] = z;
        POSWIATA.add(punkt.clone());
        cel.normal(x, y, z);
        return this;
    }
}
