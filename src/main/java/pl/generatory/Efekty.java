package pl.generatory;

import com.mojang.blaze3d.systems.RenderSystem;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.ActionResult;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.BufferRenderer;
import net.minecraft.block.enums.CameraSubmersionType;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.render.Tessellator;
import net.minecraft.client.render.VertexFormat;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Ozdoby: wlasne niebo i czasteczki wokol gracza. */
public class Efekty {
    public static final String[] CZASTKI = {"Kwadraty", "Kółka", "Sześciokąty", "Gwiazdki",
            "Serca", "Błyski", "Śnieżynki", "Kwiatki", "Pierścienie", "Księżyce"};

    private static final int PASY = 48;
    private static final int KLINY = 96;
    private static final int[][] BARWY = new int[PASY + 1][KLINY + 1];
    private static long liczone = 0;
    private static int liczonyStyl = -1;

    public static void start() {
        WorldRenderEvents.AFTER_TRANSLUCENT.register(context -> {
            niebo(context);
            czasteczki(context);
            uderzenia(context);
        });
        AttackEntityCallback.EVENT.register((gracz, swiat, reka, cel, trafienie) -> {
            if (swiat.isClient && Zapis.WYGLAD.uderzenie && cel instanceof LivingEntity) {
                wybuch(cel.getX(), cel.getBodyY(0.6), cel.getZ());
            }
            return ActionResult.PASS; // nie zmieniamy samego ataku
        });
    }

    /** Czastka po uderzeniu: miejsce startu, predkosc i czas powstania. */
    private record Iskra(double x, double y, double z, double vx, double vy, double vz, long start) {}

    private static final List<Iskra> ISKRY = new ArrayList<>();
    private static final Random LOSOWE = new Random();
    private static final long CZAS_ISKRY = 800;

    private static void wybuch(double x, double y, double z) {
        long teraz = System.currentTimeMillis();
        for (int i = 0; i < 24 && ISKRY.size() < 240; i++) {
            double kat = LOSOWE.nextDouble() * 2 * Math.PI;
            double sila = 1 + LOSOWE.nextDouble() * 2;
            ISKRY.add(new Iskra(x, y, z, Math.cos(kat) * sila, LOSOWE.nextDouble() * 3,
                    Math.sin(kat) * sila, teraz));
        }
    }

    private static void uderzenia(WorldRenderContext context) {
        long teraz = System.currentTimeMillis();
        ISKRY.removeIf(i -> teraz - i.start() >= CZAS_ISKRY);
        if (ISKRY.isEmpty()) return;

        Zapis.Wyglad w = Zapis.WYGLAD;
        int ksztalt = Math.floorMod(w.stylHit, CZASTKI.length);
        float rozmiar = new float[]{0.04f, 0.07f, 0.11f, 0.16f}[Math.floorMod(w.rozmiarHit, 4)];
        Vec3d kamera = context.camera().getPos();
        Matrix4f m = context.matrixStack().peek().getPositionMatrix();
        Vector3f prawo = new Vector3f(1, 0, 0).rotate(context.camera().getRotation());
        Vector3f gora = new Vector3f(0, 1, 0).rotate(context.camera().getRotation());

        BufferBuilder b = Tessellator.getInstance()
                .begin(VertexFormat.DrawMode.TRIANGLES, VertexFormats.POSITION_COLOR);
        for (Iskra i : ISKRY) {
            double t = (teraz - i.start()) / 1000.0;
            float x = (float) (i.x() + i.vx() * t - kamera.x);
            float y = (float) (i.y() + i.vy() * t - 4 * t * t - kamera.y);
            float z = (float) (i.z() + i.vz() * t - kamera.z);
            int alfa = (int) (255 * (1 - (teraz - i.start()) / (double) CZAS_ISKRY));
            // kazda iskra obraca sie w swoim tempie
            float kat = (float) (t * 5 * Math.signum(i.vx()) + i.vz());
            ksztalt(b, m, x, y, z, prawo, gora, rozmiar, ksztalt, (alfa << 24) | (w.kolorHit & 0xFFFFFF), kat);
        }
        rysuj(b);
    }

    /** Liczba pseudolosowa 0..1 dla danego miejsca w swiecie. */
    private static float los(long x, long y, long z, int nr) {
        long h = x * 341873128712L + y * 132897987541L + z * 42317861L + nr * 1274126177L;
        h = (h ^ (h >>> 27)) * 0x94D049BB133111EBL;
        return ((h ^ (h >>> 31)) >>> 40) / (float) (1 << 24);
    }

    /** Wlasne czasteczki: siatka w swiecie, odstep miedzy nimi mozna zmieniac. */
    private static void czasteczki(WorldRenderContext context) {
        Zapis.Wyglad w = Zapis.WYGLAD;
        if (!w.czastki) return;

        int ksztalt = Math.floorMod(w.stylCzastek, CZASTKI.length);
        float rozmiar = new float[]{0.04f, 0.08f, 0.14f, 0.24f}[Math.floorMod(w.rozmiarCzastek, 4)];
        double odstep = new double[]{2, 3, 4.5, 7}[Math.floorMod(w.odstep, 4)];
        double zasieg = 14;

        Vec3d kamera = context.camera().getPos();
        Matrix4f m = context.matrixStack().peek().getPositionMatrix();
        // wektory "w prawo" i "w gore" patrzac z kamery
        Vector3f prawo = new Vector3f(1, 0, 0).rotate(context.camera().getRotation());
        Vector3f gora = new Vector3f(0, 1, 0).rotate(context.camera().getRotation());
        double opad = w.spadanie ? (System.currentTimeMillis() % 3600000L) / 1000.0 * 0.6 : 0;

        BufferBuilder b = Tessellator.getInstance()
                .begin(VertexFormat.DrawMode.TRIANGLES, VertexFormats.POSITION_COLOR);
        // jeden niewidoczny trojkat, zeby bufor nigdy nie byl pusty
        for (int i = 0; i < 3; i++) b.vertex(m, 0, 0, 0).color(0);

        int n = (int) Math.ceil(zasieg / odstep);
        long cx = (long) Math.floor(kamera.x / odstep);
        long cy = (long) Math.floor((kamera.y + opad) / odstep);
        long cz = (long) Math.floor(kamera.z / odstep);
        for (long x = cx - n; x <= cx + n; x++) {
            for (long y = cy - n; y <= cy + n; y++) {
                for (long z = cz - n; z <= cz + n; z++) {
                    float dx = (float) ((x + los(x, y, z, 1)) * odstep - kamera.x);
                    float dy = (float) ((y + los(x, y, z, 2)) * odstep - opad - kamera.y);
                    float dz = (float) ((z + los(x, y, z, 3)) * odstep - kamera.z);
                    double dal = Math.sqrt(dx * dx + dy * dy + dz * dz);
                    if (dal > zasieg || dal < 1) continue;
                    // im dalej, tym bardziej przezroczyste
                    int alfa = (int) (230 * Math.min(1, (zasieg - dal) / 5));
                    double faza = los(x, y, z, 4) * 2 * Math.PI;
                    double sek = (System.currentTimeMillis() % 3600000L) / 1000.0;
                    // serca i ksiezyce tylko sie kolysza, reszta powoli wiruje
                    float kat = (float) (ksztalt == 4 || ksztalt == 9
                            ? Math.sin(sek * 1.5 + faza) * 0.35 : sek * 0.8 + faza);
                    ksztalt(b, m, dx, dy, dz, prawo, gora, rozmiar, ksztalt,
                            (alfa << 24) | (w.kolorCzastek & 0xFFFFFF), kat);
                }
            }
        }
        rysuj(b);
    }

    /** Jedna czastka: miekka poswiata i wybrany wzor, obrocony o kat. */
    private static void ksztalt(BufferBuilder b, Matrix4f m, float x, float y, float z,
                                Vector3f prawo, Vector3f gora, float r, int ksztalt, int kolor, float kat) {
        float cos = (float) Math.cos(kat), sin = (float) Math.sin(kat);
        // osie czastki obrocone w plaszczyznie ekranu
        Vector3f u = new Vector3f(prawo).mul(cos).add(gora.x * sin, gora.y * sin, gora.z * sin);
        Vector3f v = new Vector3f(gora).mul(cos).sub(prawo.x * sin, prawo.y * sin, prawo.z * sin);
        Vector3f s = new Vector3f(x, y, z);
        int alfa = kolor >>> 24;
        int blask = (alfa / 4 << 24) | (kolor & 0xFFFFFF);
        int zero = kolor & 0xFFFFFF;
        // srodek jasniejszy niz brzegi
        int jasny = (alfa << 24) | rozjasnij(kolor);

        for (int i = 0; i < 8; i++) {
            double a1 = i * Math.PI / 4, a2 = (i + 1) * Math.PI / 4;
            wierzch(b, m, s, u, v, 0, 0, blask);
            wierzch(b, m, s, u, v, Math.cos(a1) * r * 2.2, Math.sin(a1) * r * 2.2, zero);
            wierzch(b, m, s, u, v, Math.cos(a2) * r * 2.2, Math.sin(a2) * r * 2.2, zero);
        }

        switch (ksztalt) {
            case 6 -> { // sniezynka: szesc ramion z galazkami
                for (int i = 0; i < 6; i++) {
                    double a = i * Math.PI / 3;
                    double cx = Math.cos(a), cy = Math.sin(a);
                    double dl = r * 1.5, sr = r * 0.11;
                    kreska(b, m, s, u, v, 0, 0, cx * dl, cy * dl, sr, jasny, kolor);
                    for (int strona = -1; strona <= 1; strona += 2) {
                        double bok = a + strona * Math.PI / 4;
                        kreska(b, m, s, u, v, cx * dl * 0.55, cy * dl * 0.55,
                                cx * dl * 0.55 + Math.cos(bok) * r * 0.55,
                                cy * dl * 0.55 + Math.sin(bok) * r * 0.55, sr * 0.8, kolor, kolor);
                    }
                }
            }
            case 8 -> { // pierscien
                for (int i = 0; i < 20; i++) {
                    double a1 = i * Math.PI / 10, a2 = (i + 1) * Math.PI / 10;
                    pas(b, m, s, u, v,
                            Math.cos(a1) * r * 1.2, Math.sin(a1) * r * 1.2, Math.cos(a2) * r * 1.2, Math.sin(a2) * r * 1.2,
                            Math.cos(a1) * r * 0.8, Math.sin(a1) * r * 0.8, Math.cos(a2) * r * 0.8, Math.sin(a2) * r * 0.8,
                            kolor, jasny);
                }
            }
            case 9 -> { // polksiezyc
                for (int i = 0; i < 16; i++) {
                    double a1 = -Math.PI / 2 + i * Math.PI / 16, a2 = a1 + Math.PI / 16;
                    pas(b, m, s, u, v,
                            r * 0.65 - Math.cos(a1) * r * 1.3, Math.sin(a1) * r * 1.3, r * 0.65 - Math.cos(a2) * r * 1.3, Math.sin(a2) * r * 1.3,
                            r * 0.65 - Math.cos(a1) * r * 0.45, Math.sin(a1) * r * 1.3, r * 0.65 - Math.cos(a2) * r * 0.45, Math.sin(a2) * r * 1.3,
                            kolor, jasny);
                }
            }
            default -> {
                int rogi = switch (ksztalt) {
                    case 0 -> 4;
                    case 1 -> 16;
                    case 2 -> 6;
                    case 3 -> 10;
                    case 7 -> 40;
                    default -> 32;
                };
                for (int i = 0; i < rogi; i++) {
                    wierzch(b, m, s, u, v, 0, 0, jasny);
                    for (int j = i; j <= i + 1; j++) {
                        double t = 2 * Math.PI * j / rogi;
                        double px, py;
                        if (ksztalt == 4) { // serce
                            double sn = Math.sin(t);
                            px = sn * sn * sn * r * 1.3;
                            py = (13 * Math.cos(t) - 5 * Math.cos(2 * t) - 2 * Math.cos(3 * t) - Math.cos(4 * t))
                                    / 16 * r * 1.3;
                        } else if (ksztalt == 5) { // blysk o czterech ramionach
                            double cs = Math.cos(t), sn = Math.sin(t);
                            px = cs * cs * cs * r * 1.8;
                            py = sn * sn * sn * r * 1.8;
                        } else {
                            double a = t + (ksztalt == 0 ? Math.PI / 4 : Math.PI / 2);
                            double dl = r;
                            if (ksztalt == 3 && j % 2 == 1) dl = r * 0.45; // gwiazdka
                            if (ksztalt == 7) dl = r * (0.45 + 0.9 * Math.abs(Math.cos(2.5 * t))); // piec platkow
                            px = Math.cos(a) * dl;
                            py = Math.sin(a) * dl;
                        }
                        wierzch(b, m, s, u, v, px, py, kolor);
                    }
                }
            }
        }
    }

    private static int rozjasnij(int kolor) {
        int r = ((kolor >> 16 & 255) + 255) / 2;
        int g = ((kolor >> 8 & 255) + 255) / 2;
        int n = ((kolor & 255) + 255) / 2;
        return r << 16 | g << 8 | n;
    }

    private static void wierzch(BufferBuilder b, Matrix4f m, Vector3f s, Vector3f u, Vector3f v,
                                double a, double c, int kolor) {
        float fa = (float) a, fc = (float) c;
        b.vertex(m, s.x + u.x * fa + v.x * fc, s.y + u.y * fa + v.y * fc, s.z + u.z * fa + v.z * fc).color(kolor);
    }

    /** Czworokat z dwoch trojkatow: brzeg zewnetrzny (1-2) i wewnetrzny (3-4). */
    private static void pas(BufferBuilder b, Matrix4f m, Vector3f s, Vector3f u, Vector3f v,
                            double x1, double y1, double x2, double y2, double x3, double y3, double x4, double y4,
                            int zewn, int wewn) {
        wierzch(b, m, s, u, v, x1, y1, zewn);
        wierzch(b, m, s, u, v, x2, y2, zewn);
        wierzch(b, m, s, u, v, x4, y4, wewn);
        wierzch(b, m, s, u, v, x1, y1, zewn);
        wierzch(b, m, s, u, v, x4, y4, wewn);
        wierzch(b, m, s, u, v, x3, y3, wewn);
    }

    private static void kreska(BufferBuilder b, Matrix4f m, Vector3f s, Vector3f u, Vector3f v,
                               double x1, double y1, double x2, double y2, double grubosc, int kolor1, int kolor2) {
        double dl = Math.hypot(x2 - x1, y2 - y1);
        double nx = -(y2 - y1) / dl * grubosc, ny = (x2 - x1) / dl * grubosc;
        wierzch(b, m, s, u, v, x1 + nx, y1 + ny, kolor1);
        wierzch(b, m, s, u, v, x2 + nx, y2 + ny, kolor2);
        wierzch(b, m, s, u, v, x2 - nx, y2 - ny, kolor2);
        wierzch(b, m, s, u, v, x1 + nx, y1 + ny, kolor1);
        wierzch(b, m, s, u, v, x2 - nx, y2 - ny, kolor2);
        wierzch(b, m, s, u, v, x1 - nx, y1 - ny, kolor1);
    }

    private static void rysuj(BufferBuilder b) {
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.enableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        RenderSystem.setShader(GameRenderer::getPositionColorProgram);
        BufferRenderer.drawWithGlobalProgram(b.end());
        RenderSystem.enableCull();
        RenderSystem.depthMask(true);
        RenderSystem.disableBlend();
    }

    /** Kopula rysowana po swiecie: test glebokosci zostawia ja tylko tam, gdzie widac niebo. */
    private static void niebo(WorldRenderContext context) {
        if (!Zapis.WYGLAD.niebo) return;
        if (context.camera().getSubmersionType() != CameraSubmersionType.NONE) return;

        MinecraftClient client = MinecraftClient.getInstance();
        // dalej niz teren, ale przed granica rysowania
        float r = client.options.getClampedViewDistance() * 16 * 2f;
        int styl = Math.floorMod(Zapis.WYGLAD.stylNieba, Niebo.NAZWY.length);
        if (styl == 0) return; // zwykle niebo gry
        przelicz(styl);
        Matrix4f m = context.matrixStack().peek().getPositionMatrix();
        Zapis.Wyglad w = Zapis.WYGLAD;
        int alfa = Math.max(0, Math.min(100, w.krycie)) * 255 / 100;

        BufferBuilder b = Tessellator.getInstance()
                .begin(VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_COLOR);

        for (int i = 0; i < PASY; i++) {
            double a1 = -Math.PI / 2 + Math.PI * i / PASY;
            double a2 = -Math.PI / 2 + Math.PI * (i + 1) / PASY;
            for (int j = 0; j < KLINY; j++) {
                double f1 = 2 * Math.PI * j / KLINY;
                double f2 = 2 * Math.PI * (j + 1) / KLINY;
                punkt(b, m, r, a1, f1, BARWY[i][j] | (alfa << 24));
                punkt(b, m, r, a1, f2, BARWY[i][j + 1] | (alfa << 24));
                punkt(b, m, r, a2, f2, BARWY[i + 1][j + 1] | (alfa << 24));
                punkt(b, m, r, a2, f1, BARWY[i + 1][j] | (alfa << 24));
            }
        }
        if (styl == 7) siatka(b, m, r * 0.995f, alfa);

        // gwiazdy: to samo ziarno, wiec zawsze w tych samych miejscach
        Random g = new Random(1234);
        int ile = new int[]{0, 200, 500, 1200}[Math.floorMod(w.gwiazdy, 4)];
        float wielkosc = new float[]{0.6f, 1f, 1.9f}[Math.floorMod(w.rozmiarGwiazd, 3)];
        // pelny obrot gwiazd trwa 4 minuty
        double przesun = w.obrot ? (System.currentTimeMillis() % 240000L) / 240000.0 * 2 * Math.PI : 0;
        for (int i = 0; i < ile; i++) {
            double a = Math.asin(g.nextDouble() * 0.95 + 0.05);
            double f = g.nextDouble() * 2 * Math.PI + przesun;
            double s = (0.0012 + g.nextDouble() * 0.0022) * wielkosc;
            double mruga = w.mruganie ? 0.65 + 0.35 * Math.sin(System.currentTimeMillis() / 500.0 + i) : 1;
            int k = ((int) (255 * mruga) << 24) | (w.kolorGwiazd & 0xFFFFFF);
            float rg = r * 0.99f;
            double df = s / Math.cos(a);
            punkt(b, m, rg, a - s, f, k);
            punkt(b, m, rg, a, f + df, k);
            punkt(b, m, rg, a + s, f, k);
            punkt(b, m, rg, a, f - df, k);
        }

        rysuj(b);
        obiekty(m, r * 0.97f, w);
    }

    /** Kolo lub pierscien na niebie: od promienia r1 (kolor1) do r2 (kolor2). */
    private static void pierscien(BufferBuilder b, Matrix4f m, float r, Vector3f kier,
                                  float r1, float r2, float splaszczenie, float nachylenie,
                                  int kolor1, int kolor2, int od, int ile) {
        Vector3f u = new Vector3f(kier).cross(0, 1, 0).normalize();
        Vector3f v = new Vector3f(u).cross(kier).normalize();
        u.rotateAxis(nachylenie, kier.x, kier.y, kier.z);
        v.rotateAxis(nachylenie, kier.x, kier.y, kier.z);
        int kroki = 48;
        for (int i = od; i < od + ile; i++) {
            double a1 = 2 * Math.PI * i / kroki;
            double a2 = 2 * Math.PI * (i + 1) / kroki;
            float[][] p = {{(float) a1, r1}, {(float) a2, r1}, {(float) a2, r2},
                    {(float) a1, r1}, {(float) a2, r2}, {(float) a1, r2}};
            for (float[] q : p) {
                float x = (float) Math.cos(q[0]) * q[1];
                float y = (float) Math.sin(q[0]) * q[1] * splaszczenie;
                Vector3f poz = new Vector3f(kier)
                        .add(u.x * x + v.x * y, u.y * x + v.y * y, u.z * x + v.z * y).mul(r);
                b.vertex(m, poz.x, poz.y, poz.z).color(q[1] == r1 ? kolor1 : kolor2);
            }
        }
    }

    private static void kolo(BufferBuilder b, Matrix4f m, float r, Vector3f kier, float promien,
                             int srodek, int brzeg) {
        pierscien(b, m, r, kier, 0, promien, 1, 0, srodek, brzeg, 0, 48);
    }

    private static void obiekty(Matrix4f m, float r, Zapis.Wyglad w) {
        if (!(w.czarnaDziura || w.planeta || w.ksiezyc || w.mglawica || w.spadajace)) return;
        BufferBuilder b = Tessellator.getInstance()
                .begin(VertexFormat.DrawMode.TRIANGLES, VertexFormats.POSITION_COLOR);
        // niewidoczny trojkat, zeby bufor nigdy nie byl pusty
        for (int i = 0; i < 3; i++) b.vertex(m, 0, 0, 0).color(0);

        if (w.mglawica) {
            int[] barwy = {0x55B04CFF, 0x454C8CFF, 0x40FF4CA8, 0x3840E0D0};
            Random g = new Random(77);
            for (int i = 0; i < 14; i++) {
                Vector3f k = new Vector3f(-0.6f + g.nextFloat() * 0.7f, 0.35f + g.nextFloat() * 0.3f,
                        0.55f + g.nextFloat() * 0.4f).normalize();
                int c = barwy[i % barwy.length];
                kolo(b, m, r, k, 0.12f + g.nextFloat() * 0.2f, c, c & 0x00FFFFFF);
            }
        }
        if (w.czarnaDziura) {
            Vector3f k = new Vector3f(0.55f, 0.6f, -0.55f).normalize();
            float obrot = 0.35f;
            // poswiata, dysk za dziura, czarne kolo, obwodka i przednia czesc dysku
            pierscien(b, m, r, k, 0.12f, 0.34f, 1, 0, 0x70FF7A20, 0x00FF7A20, 0, 48);
            pierscien(b, m, r, k, 0.14f, 0.33f, 0.28f, obrot, 0xFFFFD890, 0x00FF5A10, 0, 48);
            kolo(b, m, r, k, 0.13f, 0xFF000000, 0xFF000000);
            pierscien(b, m, r, k, 0.13f, 0.155f, 1, 0, 0xFFFFF0C0, 0x40FF9030, 0, 48);
            pierscien(b, m, r, k, 0.14f, 0.33f, 0.28f, obrot, 0xFFFFD890, 0x00FF5A10, 24, 24);
        }
        if (w.planeta) {
            Vector3f k = new Vector3f(-0.7f, 0.45f, -0.45f).normalize();
            pierscien(b, m, r, k, 0.14f, 0.22f, 0.25f, -0.4f, 0xC0E8C890, 0x50A08060, 0, 24);
            kolo(b, m, r, k, 0.11f, 0xFFE0A060, 0xFF70402C);
            pierscien(b, m, r, k, 0.14f, 0.22f, 0.25f, -0.4f, 0xC0E8C890, 0x50A08060, 24, 24);
        }
        if (w.ksiezyc) {
            Vector3f k = new Vector3f(0.15f, 0.7f, 0.65f).normalize();
            pierscien(b, m, r, k, 0.075f, 0.18f, 1, 0, 0x50C8D8FF, 0x00C8D8FF, 0, 48);
            kolo(b, m, r, k, 0.075f, 0xFFF4F6FF, 0xFFC4CCE0);
        }
        if (w.spadajace) {
            long czas = System.currentTimeMillis();
            for (int i = 0; i < 4; i++) {
                long okres = 2600 + i * 900L;
                float t = (czas % okres) / (float) okres * 3;
                if (t > 1) continue;
                Random g = new Random(czas / okres * 31 + i);
                double f = g.nextDouble() * 2 * Math.PI;
                Vector3f start = new Vector3f((float) Math.cos(f), 0.6f + g.nextFloat() * 0.4f,
                        (float) Math.sin(f)).normalize();
                Vector3f lot = new Vector3f(start).cross(0, 1, 0).normalize().add(0, -0.5f, 0).mul(0.5f);
                Vector3f glowa = new Vector3f(start).add(new Vector3f(lot).mul(t)).mul(r);
                Vector3f ogon = new Vector3f(start).add(new Vector3f(lot).mul(Math.max(0, t - 0.3f))).mul(r);
                Vector3f bok = new Vector3f(lot).cross(start).normalize().mul(r * 0.003f);
                b.vertex(m, glowa.x + bok.x, glowa.y + bok.y, glowa.z + bok.z).color(0xFFFFFFFF);
                b.vertex(m, glowa.x - bok.x, glowa.y - bok.y, glowa.z - bok.z).color(0xFFFFFFFF);
                b.vertex(m, ogon.x, ogon.y, ogon.z).color(0x00FFFFFF);
            }
        }
        rysuj(b);
    }

    /** Kolory wierzcholkow liczymy najwyzej 20 razy na sekunde, zeby nie spadaly FPS. */
    private static void przelicz(int styl) {
        long teraz = System.currentTimeMillis();
        if (styl == liczonyStyl && teraz - liczone < 50) return;
        liczone = teraz;
        liczonyStyl = styl;
        double t = (teraz % 3600000L) / 1000.0;
        for (int i = 0; i <= PASY; i++) {
            double a = -Math.PI / 2 + Math.PI * i / PASY;
            for (int j = 0; j <= KLINY; j++) {
                double f = 2 * Math.PI * j / KLINY;
                BARWY[i][j] = Niebo.kolor(styl, Math.cos(a) * Math.cos(f), Math.sin(a),
                        Math.cos(a) * Math.sin(f), t);
            }
        }
    }

    /** Neonowa siatka dla stylu Cyber. */
    private static void siatka(BufferBuilder b, Matrix4f m, float r, int alfa) {
        int k = (alfa << 24) | 0x30E0FF;
        double s = 0.003;
        for (int i = 0; i < 24; i++) {
            double f = 2 * Math.PI * i / 24;
            for (int j = 0; j < 16; j++) {
                double a1 = j * 0.08, a2 = a1 + 0.08;
                punkt(b, m, r, a1, f - s, k);
                punkt(b, m, r, a1, f + s, k);
                punkt(b, m, r, a2, f + s, k);
                punkt(b, m, r, a2, f - s, k);
            }
        }
        for (int i = 0; i < 8; i++) {
            double a = i * 0.16 + 0.02;
            for (int j = 0; j < 64; j++) {
                double f1 = 2 * Math.PI * j / 64, f2 = 2 * Math.PI * (j + 1) / 64;
                punkt(b, m, r, a - s, f1, k);
                punkt(b, m, r, a - s, f2, k);
                punkt(b, m, r, a + s, f2, k);
                punkt(b, m, r, a + s, f1, k);
            }
        }
    }

    private static void punkt(BufferBuilder b, Matrix4f m, float r, double wys, double obrot, int kolor) {
        float x = (float) (Math.cos(wys) * Math.cos(obrot)) * r;
        float y = (float) Math.sin(wys) * r;
        float z = (float) (Math.cos(wys) * Math.sin(obrot)) * r;
        b.vertex(m, x, y, z).color(kolor);
    }
}
