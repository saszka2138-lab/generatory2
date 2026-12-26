package pl.generatory;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import org.lwjgl.glfw.GLFW;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.BufferRenderer;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.render.Tessellator;
import net.minecraft.client.render.VertexFormat;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.render.WorldRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.List;

public class GeneratoryMod implements ClientModInitializer {
    private record Wynik(Generator g, List<BlockPos> bloki, Box obszar) {}

    private static final List<Wynik> PODSWIETLONE = new ArrayList<>();
    private int licznik = 0;
    public static KeyBinding otworz;
    private final Set<String> wcisnieteOpcje = new HashSet<>();
    private final boolean[] bindWcisniety = new boolean[4];

    @Override
    public void onInitializeClient() {
        Zapis.wczytaj();
        Efekty.start();
        Dodatki.start();

        // menu pod prawym shiftem (mozna zmienic w ustawieniach sterowania)
        otworz = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "Menu KVXCvis", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_RIGHT_SHIFT, "KVXCvis"));

        ClientTickEvents.END_CLIENT_TICK.register(this::klawisze);

        // co pol sekundy sprawdzamy, gdzie sa bloki
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (++licznik >= 10) {
                licznik = 0;
                skanuj(client);
            }
        });

        WorldRenderEvents.AFTER_TRANSLUCENT.register(this::rysuj);
    }

    private void klawisze(MinecraftClient client) {
        while (otworz.wasPressed()) {
            if (client.currentScreen == null) client.setScreen(new GeneratorScreen());
        }
        Zapis.Wyglad w = Zapis.WYGLAD;
        int[] bindy = {w.bind, w.bindNiebo, w.bindCzastki, w.bindAspect};
        for (int i = 0; i < bindy.length; i++) {
            boolean teraz = bindy[i] != -1
                    && InputUtil.isKeyPressed(client.getWindow().getHandle(), bindy[i]);
            // przelaczamy raz na nacisniecie i tylko w grze
            if (teraz && !bindWcisniety[i] && client.currentScreen == null) {
                if (i == 0) w.aktywny = !w.aktywny;
                else if (i == 1) w.niebo = !w.niebo;
                else if (i == 2) w.czastki = !w.czastki;
                else w.aspect = !w.aspect;
                Zapis.zapiszWyglad();
            }
            bindWcisniety[i] = teraz;
        }
        for (Map.Entry<String, Integer> e : w.klawisze.entrySet()) {
            boolean teraz = InputUtil.isKeyPressed(client.getWindow().getHandle(), e.getValue());
            if (!teraz) {
                wcisnieteOpcje.remove(e.getKey());
            } else if (wcisnieteOpcje.add(e.getKey()) && client.currentScreen == null) {
                Zapis.przelacz(e.getKey());
                Zapis.zapiszWyglad();
            }
        }
    }

    private void skanuj(MinecraftClient client) {
        PODSWIETLONE.clear();
        if (client.world == null) return;
        String wymiar = client.world.getRegistryKey().getValue().toString();

        for (Generator g : Zapis.LISTA) {
            if (!g.gotowy() || !wymiar.equals(g.wymiar) || g.rozmiar() > Generator.MAX_BLOKOW) continue;
            BlockPos a = new BlockPos(g.rog1[0], g.rog1[1], g.rog1[2]);
            BlockPos b = new BlockPos(g.rog2[0], g.rog2[1], g.rog2[2]);
            List<BlockPos> bloki = new ArrayList<>();
            for (BlockPos pos : BlockPos.iterate(a, b)) {
                // niezaladowane chunki zwracaja powietrze
                if (!client.world.getBlockState(pos).isAir()) {
                    bloki.add(pos.toImmutable());
                }
            }
            if (!bloki.isEmpty()) {
                Box obszar = new Box(a).union(new Box(b));
                PODSWIETLONE.add(new Wynik(g, bloki, obszar));
            }
        }
    }

    private void rysuj(WorldRenderContext context) {
        if (!Zapis.WYGLAD.aktywny || PODSWIETLONE.isEmpty()) return;

        MatrixStack matrices = context.matrixStack();
        Vec3d kamera = context.camera().getPos();

        for (Wynik wynik : PODSWIETLONE) {
            Generator g = wynik.g();
            // wylaczenie dziala od razu, bez czekania na skan
            if (!g.wlaczony) continue;

            BufferBuilder linie = Tessellator.getInstance()
                    .begin(VertexFormat.DrawMode.LINES, VertexFormats.LINES);
            float r = (g.kolor >> 16 & 255) / 255f;
            float gr = (g.kolor >> 8 & 255) / 255f;
            float nb = (g.kolor & 255) / 255f;

            matrices.push();
            matrices.translate(-kamera.x, -kamera.y, -kamera.z);
            if (g.calyObszar) {
                WorldRenderer.drawBox(matrices, linie, wynik.obszar().expand(0.005), r, gr, nb, 1.0f);
            } else {
                for (BlockPos pos : wynik.bloki()) {
                    WorldRenderer.drawBox(matrices, linie, new Box(pos).expand(0.003), r, gr, nb, 1.0f);
                }
            }
            matrices.pop();

            // bez testu glebokosci ramki widac przez sciany
            if (g.przezSciany) RenderSystem.disableDepthTest();
            else RenderSystem.enableDepthTest();
            RenderSystem.setShader(GameRenderer::getRenderTypeLinesProgram);
            RenderSystem.lineWidth(g.grubosc);
            BufferRenderer.drawWithGlobalProgram(linie.end());
        }
        RenderSystem.lineWidth(1.0f);
        RenderSystem.enableDepthTest();
    }
}
