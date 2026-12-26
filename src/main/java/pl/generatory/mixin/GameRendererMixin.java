package pl.generatory.mixin;

import net.minecraft.client.render.GameRenderer;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import net.minecraft.client.render.Camera;
import net.minecraft.client.util.math.MatrixStack;
import pl.generatory.Dodatki;
import pl.generatory.Zapis;

/** Aspect ratio: mniej niz 1 = szerszy obraz gry, wiecej niz 1 = wezszy. */
@Mixin(GameRenderer.class)
public class GameRendererMixin {
    @Inject(method = "getFov", at = @At("RETURN"), cancellable = true)
    private void generatory$zoom(Camera camera, float tickDelta, boolean zmienne, CallbackInfoReturnable<Double> cir) {
        if (zmienne && Zapis.WYGLAD.zoom && Dodatki.przybliza()) {
            cir.setReturnValue(cir.getReturnValue() / new int[]{4, 6, 8, 2}[pl.generatory.Opcje.o("zoom.moc") % 4]);
        }
    }

    @Inject(method = "bobView", at = @At("HEAD"), cancellable = true)
    private void generatory$bujanie(MatrixStack matrices, float tickDelta, CallbackInfo ci) {
        if (Zapis.WYGLAD.bezTrzesienia && pl.generatory.Opcje.o("ns.bujanie") == 0) ci.cancel();
    }

    @Inject(method = "tiltViewWhenHurt", at = @At("HEAD"), cancellable = true)
    private void generatory$wstrzas(MatrixStack matrices, float tickDelta, CallbackInfo ci) {
        if (Zapis.WYGLAD.bezTrzesienia && pl.generatory.Opcje.o("ns.wstrzas") == 0) ci.cancel();
    }

    @Inject(method = "getBasicProjectionMatrix", at = @At("RETURN"))
    private void generatory$proporcje(double fov, CallbackInfoReturnable<Matrix4f> cir) {
        float p = Math.max(0.5f, Math.min(5f, Zapis.WYGLAD.proporcje));
        if (!Zapis.WYGLAD.aspect || p == 1f) return;
        Matrix4f m = cir.getReturnValue();
        m.m00(m.m00() / p);
    }
}
