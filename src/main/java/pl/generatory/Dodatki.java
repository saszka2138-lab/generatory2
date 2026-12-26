package pl.generatory;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.gui.screen.DeathScreen;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import com.mojang.blaze3d.systems.RenderSystem;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.BufferRenderer;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.render.Tessellator;
import net.minecraft.client.render.VertexFormat;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import net.minecraft.sound.SoundEvents;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import pl.generatory.mixin.OverlayTextureAccessor;
import net.minecraft.util.ActionResult;
import net.minecraft.client.util.InputUtil;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.item.ItemStack;
import org.lwjgl.glfw.GLFW;

/** Fullbright, AutoSprint, Zoom i HUD. */
public class Dodatki {
    public static KeyBinding zoom;
    private static boolean biegl = false;
    private static boolean naZiemi = true;
    private static boolean klikal = false;
    private static boolean przyblizenie = false;
    private static boolean bylo = false;
    private static int martwy = 0;

    private record Kolo(Vec3d gdzie, long czas) {}
    private static final java.util.List<Kolo> KOLA = new java.util.ArrayList<>();
    private static final java.util.List<Kolo> SLAD = new java.util.ArrayList<>();
    private static int ustawiony = 0xB20000FF; // ABGR, tak rysuje gra
    private static final java.util.ArrayDeque<Long> KLIKI = new java.util.ArrayDeque<>();

    public static void start() {
        zoom = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "Zoom", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_C, "KVXCvis"));
        ClientTickEvents.END_CLIENT_TICK.register(Dodatki::tik);
        AttackEntityCallback.EVENT.register((gracz, swiat, reka, cel, wynik) -> {
            if (swiat.isClient && Zapis.WYGLAD.dzwiek) {
                int typ = Opcje.o("hs.typ");
                float glos = new float[]{0.4f, 0.8f, 0.2f}[Opcje.o("hs.glos") % 3];
                gracz.playSound(typ == 1 ? SoundEvents.BLOCK_NOTE_BLOCK_BELL.value()
                        : typ == 2 ? SoundEvents.BLOCK_NOTE_BLOCK_PLING.value()
                        : SoundEvents.ENTITY_EXPERIENCE_ORB_PICKUP, glos, 1.6f);
            }
            return ActionResult.PASS;
        });
        HudRenderCallback.EVENT.register((context, licznik) -> hud(context));
        WorldRenderEvents.AFTER_TRANSLUCENT.register(Dodatki::swiat);
    }

    private static void tik(MinecraftClient client) {
        if (client.player == null) return;
        Zapis.Wyglad w = Zapis.WYGLAD;
        // wlaczony: wybrany, mocniejszy kolor (mniejsza alfa); wylaczony: jak w grze
        int k = w.hitColor ? w.kolorTrafienia : 0xFF0000;
        int abgr = (w.hitColor ? 0x70000000 : 0xB2000000) | (k & 255) << 16 | (k & 0xFF00) | (k >> 16 & 255);
        if (abgr != ustawiony) pomaluj(client, abgr);

        // efekt tylko po stronie klienta; nieskonczony = nasz, prawdziwych mikstur nie ruszamy
        var p = client.player;
        boolean jasno = w.fullbright && (Opcje.o("fb.tryb") == 0 || p.getY() < 60);
        StatusEffectInstance efekt = p.getStatusEffect(StatusEffects.NIGHT_VISION);
        if (jasno && efekt == null) {
            p.addStatusEffect(new StatusEffectInstance(StatusEffects.NIGHT_VISION,
                    StatusEffectInstance.INFINITE, 0, false, false, false));
        } else if (!jasno && efekt != null && efekt.isInfinite()) {
            p.removeStatusEffect(StatusEffects.NIGHT_VISION);
        }

        while (zoom.wasPressed()) przyblizenie = !przyblizenie;

        if (client.currentScreen instanceof DeathScreen) {
            if (martwy++ == 0 && Opcje.o("rs.kordy") == 1 && w.respawn) {
                p.sendMessage(net.minecraft.text.Text.literal(
                        "Zginąłeś: " + p.getBlockX() + " " + p.getBlockY() + " " + p.getBlockZ()), false);
            }
            if (w.respawn && martwy > new int[]{0, 20, 60}[Opcje.o("rs.czas") % 3]) {
                p.requestRespawn();
                client.setScreen(null);
            }
        } else {
            martwy = 0;
        }

        long teraz = System.currentTimeMillis();
        if (w.skok && naZiemi && !p.isOnGround() && p.getVelocity().y > 0) {
            KOLA.add(new Kolo(p.getPos(), teraz));
        }
        naZiemi = p.isOnGround();
        if (w.slad) SLAD.add(new Kolo(p.getPos(), teraz));
        else SLAD.clear();
        SLAD.removeIf(wpis -> teraz - wpis.czas() > czasSladu());
        KOLA.removeIf(wpis -> teraz - wpis.czas() > czasKola());

        boolean pekanie = w.alertZbroi && peka(client);
        if (pekanie && !bylo && Opcje.o("al.dzwiek") == 1) p.playSound(SoundEvents.BLOCK_NOTE_BLOCK_BELL.value(), 1f, 1f);
        bylo = pekanie;

        boolean biegnij = w.autoSprint && client.currentScreen == null && client.options.forwardKey.isPressed()
                && (Opcje.o("as.woda") == 0 || !p.isTouchingWater());
        if (biegnij) client.options.sprintKey.setPressed(true);
        else if (biegl) client.options.sprintKey.setPressed(false);
        biegl = biegnij;
    }

    public static boolean przybliza() {
        return Opcje.o("zoom.tryb") == 1 ? przyblizenie : zoom.isPressed();
    }

    private static boolean peka(MinecraftClient client) {
        int prog = 10 + 10 * (Opcje.o("al.prog") % 3);
        for (ItemStack rzecz : client.player.getArmorItems()) {
            if (!rzecz.isEmpty() && rzecz.isDamageable()
                    && (rzecz.getMaxDamage() - rzecz.getDamage()) * 100 < rzecz.getMaxDamage() * prog) return true;
        }
        return false;
    }

    private static long czasKola() {
        return new long[]{700, 1200, 450}[Opcje.o("jc.czas") % 3];
    }

    private static long czasSladu() {
        return new long[]{900, 2000, 400}[Opcje.o("tr.dlugosc") % 3];
    }

    private static void swiat(WorldRenderContext context) {
        Zapis.Wyglad w = Zapis.WYGLAD;
        if ((!w.skok || KOLA.isEmpty()) && (!w.slad || SLAD.size() < 2)) return;
        Vec3d kamera = context.camera().getPos();
        Matrix4f m = context.matrixStack().peek().getPositionMatrix();
        long teraz = System.currentTimeMillis();

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableCull();
        RenderSystem.depthMask(false);
        RenderSystem.setShader(GameRenderer::getPositionColorProgram);

        if (w.skok) {
            float promien = new float[]{1.1f, 1.7f, 0.7f}[Opcje.o("jc.promien") % 3];
            int styl = Opcje.o("jc.styl") % 3;
            int k = Opcje.barwa("jc.kolor");
            for (Kolo kolo : KOLA) {
                float t = Math.min(1f, (teraz - kolo.czas()) / (float) czasKola());
                float r = promien * (1 - (1 - t) * (1 - t) * (1 - t));
                int a = (int) (230 * (1 - t));
                Vec3d s = kolo.gdzie().subtract(kamera).add(0, 0.03, 0);
                if (styl == 2) {
                    obrecz(m, s, r - 0.04f, r, k, a, a);
                } else {
                    // miekkie brzegi: przezroczyste -> pelne -> przezroczyste
                    obrecz(m, s, r * 0.55f, r, k, 0, a);
                    obrecz(m, s, r, r + 0.12f, k, a, 0);
                    if (styl == 1) obrecz(m, s, r * 0.5f, r * 0.55f, k, a, a);
                }
            }
        }

        if (w.slad && SLAD.size() >= 2) {
            int styl = Opcje.o("tr.styl") % 3;
            int k = Opcje.barwa("tr.kolor");
            float dol = styl == 1 ? 0.02f : 0.1f;
            float gora = styl == 0 ? 0.9f : styl == 1 ? 0.14f : 1.7f;
            BufferBuilder b = Tessellator.getInstance()
                    .begin(VertexFormat.DrawMode.TRIANGLE_STRIP, VertexFormats.POSITION_COLOR);
            for (Kolo punkt : SLAD) {
                float zycie = Math.max(0, 1 - (teraz - punkt.czas()) / (float) czasSladu());
                Vec3d s = punkt.gdzie().subtract(kamera);
                punkt(b, m, s.x, s.y + dol, s.z, k, (int) (170 * zycie));
                punkt(b, m, s.x, s.y + dol + (gora - dol) * zycie, s.z, k, (int) (30 * zycie));
            }
            BufferRenderer.drawWithGlobalProgram(b.end());
        }

        RenderSystem.depthMask(true);
        RenderSystem.enableCull();
        RenderSystem.disableBlend();
    }

    private static void punkt(BufferBuilder b, Matrix4f m, double x, double y, double z, int k, int a) {
        b.vertex(m, (float) x, (float) y, (float) z).color(k >> 16 & 255, k >> 8 & 255, k & 255, a);
    }

    private static void obrecz(Matrix4f m, Vec3d s, float r0, float r1, int k, int a0, int a1) {
        BufferBuilder b = Tessellator.getInstance()
                .begin(VertexFormat.DrawMode.TRIANGLE_STRIP, VertexFormats.POSITION_COLOR);
        for (int i = 0; i <= 72; i++) {
            double kat = i * Math.PI / 36;
            double cos = Math.cos(kat), sin = Math.sin(kat);
            punkt(b, m, s.x + cos * r0, s.y, s.z + sin * r0, k, a0);
            punkt(b, m, s.x + cos * r1, s.y, s.z + sin * r1, k, a1);
        }
        BufferRenderer.drawWithGlobalProgram(b.end());
    }

    /** Gorna polowa tekstury nakladki to kolor trafienia. */
    private static void pomaluj(MinecraftClient client, int abgr) {
        NativeImageBackedTexture tekstura =
                ((OverlayTextureAccessor) client.gameRenderer.getOverlayTexture()).generatory$tekstura();
        NativeImage obraz = tekstura.getImage();
        if (obraz == null) return;
        for (int y = 0; y < 8; y++) {
            for (int x = 0; x < 16; x++) obraz.setColor(x, y, abgr);
        }
        tekstura.upload();
        ustawiony = abgr;
    }

    private static void klawisz(DrawContext c, String napis, int x, int y, int szer, boolean wcisniety) {
        zaokraglone(c, x, y, szer, 18, wcisniety ? 0xC0000000 | Opcje.barwa("ks.kolor") : 0x90101018);
        c.drawCenteredTextWithShadow(MinecraftClient.getInstance().textRenderer, napis,
                x + szer / 2, y + 5, 0xFFFFFF);
    }

    private static void hud(DrawContext c) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null || client.options.hudHidden) return;
        Zapis.Wyglad w = Zapis.WYGLAD;
        int szer = c.getScaledWindowWidth();
        int wys = c.getScaledWindowHeight();
        if (w.niskieHp && client.player.getHealth() <= 6 + 2 * (Opcje.o("hp.prog") % 3)) {
            int moc = new int[]{9, 13, 5}[Opcje.o("hp.moc") % 3];
            // miekkie przejscie zamiast twardych paskow
            for (int i = 0; i < 4; i++) {
                c.fillGradient(0, 0, szer, moc * (i + 1), 0x20FF0000, 0x00FF0000);
                c.fillGradient(0, wys - moc * (i + 1), szer, wys, 0x00FF0000, 0x20FF0000);
            }
        }
        if (w.celownik && client.options.getPerspective().isFirstPerson() && client.currentScreen == null) {
            int x = szer / 2, y = wys / 2, k = 0xFF000000 | Opcje.barwa("cel.kolor");
            int dl = new int[]{4, 6, 2}[Opcje.o("cel.rozmiar") % 3];
            int od = new int[]{2, 3, 1}[Opcje.o("cel.odstep") % 3];
            c.fill(x - od - dl, y, x - od, y + 1, k);
            c.fill(x + od + 1, y, x + od + 1 + dl, y + 1, k);
            c.fill(x, y - od - dl, x + 1, y - od, k);
            c.fill(x, y + od + 1, x + 1, y + od + 1 + dl, k);
            if (Opcje.o("cel.kropka") == 1) c.fill(x, y, x + 1, y + 1, k);
        }
        if (w.klawiszeHud) {
            int rog = Opcje.o("ks.rog") % 3;
            int x = rog == 2 ? 4 : szer - 62;
            int y = rog == 0 ? 4 : wys - 90;
            klawisz(c, "W", x + 20, y, 18, client.options.forwardKey.isPressed());
            klawisz(c, "A", x, y + 20, 18, client.options.leftKey.isPressed());
            klawisz(c, "S", x + 20, y + 20, 18, client.options.backKey.isPressed());
            klawisz(c, "D", x + 40, y + 20, 18, client.options.rightKey.isPressed());
            long teraz = System.currentTimeMillis();
            boolean klika = client.options.attackKey.isPressed();
            if (klika && !klikal) KLIKI.add(teraz);
            klikal = klika;
            while (!KLIKI.isEmpty() && teraz - KLIKI.peek() > 1000) KLIKI.poll();
            if (Opcje.o("ks.cps") == 0) klawisz(c, KLIKI.size() + " CPS", x, y + 40, 58, klika);
        }
        if (w.alertZbroi && peka(client)) {
            c.drawCenteredTextWithShadow(client.textRenderer, "Zbroja zaraz pęknie!", szer / 2, wys / 4, 0xFF5555);
        }
        if (w.autoSprint && Opcje.o("as.napis") == 1) {
            c.drawTextWithShadow(client.textRenderer, "AutoSprint", 4, wys - 12, 0x88FF88);
        }
        if (!w.hud) return;
        int y = 4;
        if (Opcje.o("hud.fps") == 0) y = linia(c, "FPS: " + client.getCurrentFps(), y);
        if (Opcje.o("hud.xyz") == 0) {
            y = linia(c, "XYZ: " + client.player.getBlockX() + " " + client.player.getBlockY() + " "
                    + client.player.getBlockZ(), y);
        }
        if (Opcje.o("hud.zbroja") != 0) return;
        for (ItemStack rzecz : client.player.getArmorItems()) {
            if (rzecz.isEmpty() || !rzecz.isDamageable()) continue;
            int zostalo = rzecz.getMaxDamage() - rzecz.getDamage();
            c.drawItem(rzecz, 4, y);
            c.drawTextWithShadow(client.textRenderer, String.valueOf(zostalo), 24, y + 4,
                    zostalo * 10 < rzecz.getMaxDamage() ? 0xFF5555 : 0xFFFFFF);
            y += 17;
        }
    }

    /** Linia HUD z zaokraglonym tlem; zwraca wysokosc nastepnej. */
    private static int linia(DrawContext c, String napis, int y) {
        var tr = MinecraftClient.getInstance().textRenderer;
        if (Opcje.o("hud.tlo") == 0) zaokraglone(c, 3, y - 1, tr.getWidth(napis) + 8, 11, 0x90101018);
        c.drawTextWithShadow(tr, napis, 7, y + 1, 0xFFFFFF);
        return y + 13;
    }

    private static void zaokraglone(DrawContext c, int x, int y, int w, int h, int kolor) {
        int[] wc = {3, 1, 1};
        for (int i = 0; i < 3; i++) {
            c.fill(x + wc[i], y + i, x + w - wc[i], y + i + 1, kolor);
            c.fill(x + wc[i], y + h - 1 - i, x + w - wc[i], y + h - i, kolor);
        }
        c.fill(x, y + 3, x + w, y + h - 3, kolor);
    }
}
