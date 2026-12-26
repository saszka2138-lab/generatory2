package pl.generatory.mixin;

import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.item.HeldItemRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Arm;
import net.minecraft.util.Hand;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pl.generatory.Zapis;

/** Viewmodel: polozenie i rozmiar reki z przedmiotem w pierwszej osobie. */
@Mixin(HeldItemRenderer.class)
public class HeldItemRendererMixin {
    @Inject(method = "renderFirstPersonItem", at = @At("HEAD"))
    private void generatory$przed(AbstractClientPlayerEntity gracz, float tickDelta, float pitch, Hand reka,
            float zamach, ItemStack przedmiot, float wyjmowanie, MatrixStack matrices,
            VertexConsumerProvider dostawca, int light, CallbackInfo ci) {
        matrices.push();
        Zapis.Wyglad w = Zapis.WYGLAD;
        if (!w.viewmodel) return;
        Arm ramie = reka == Hand.MAIN_HAND ? gracz.getMainArm() : gracz.getMainArm().getOpposite();
        float strona = ramie == Arm.RIGHT ? 1 : -1;
        boolean glowna = reka == Hand.MAIN_HAND;
        float s = Math.max(0.5f, Math.min(1.5f, glowna ? w.vmRozmiar : w.vmOffRozmiar));
        // X: od srodka ekranu, Y: w gore, Z: dalej od kamery
        matrices.translate(strona * (glowna ? w.vmX : w.vmOffX) * 0.5f, (glowna ? w.vmY : w.vmOffY) * 0.4f,
                -(glowna ? w.vmZ : w.vmOffZ) * 0.6f);
        matrices.translate(strona * 0.56f, -0.52f, -0.72f);
        matrices.scale(s, s, s);
        matrices.translate(-strona * 0.56f, 0.52f, 0.72f);
    }

    @Inject(method = "renderFirstPersonItem", at = @At("RETURN"))
    private void generatory$po(AbstractClientPlayerEntity gracz, float tickDelta, float pitch, Hand reka,
            float zamach, ItemStack przedmiot, float wyjmowanie, MatrixStack matrices,
            VertexConsumerProvider dostawca, int light, CallbackInfo ci) {
        matrices.pop();
    }
}
