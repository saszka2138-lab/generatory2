package pl.generatory.mixin;

import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.item.ItemRenderer;
import net.minecraft.client.render.model.BakedModel;
import net.minecraft.client.render.model.json.ModelTransformationMode;
import net.minecraft.client.texture.SpriteAtlasTexture;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import pl.generatory.Przedmioty;
import pl.generatory.Zapis;

/** Item glow: przedmioty w rece i na ziemi (ikony w ekwipunku bez zmian). */
@Mixin(ItemRenderer.class)
public class ItemRendererMixin {
    private static final String RENDER = "renderItem(Lnet/minecraft/item/ItemStack;Lnet/minecraft/client/render/model/json/ModelTransformationMode;ZLnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/VertexConsumerProvider;IILnet/minecraft/client/render/model/BakedModel;)V";

    @Unique
    private VertexConsumerProvider generatory$oryginal;

    @ModifyVariable(method = RENDER, at = @At("HEAD"), argsOnly = true)
    private VertexConsumerProvider generatory$kolor(VertexConsumerProvider dostawca, ItemStack stack,
            ModelTransformationMode tryb, boolean lewa, MatrixStack matrices, VertexConsumerProvider drugi,
            int light, int overlay, BakedModel model) {
        Zapis.Wyglad w = Zapis.WYGLAD;
        generatory$oryginal = null;
        Przedmioty.POSWIATA.clear();
        // tarcze, trojzeby itp. maja wlasne tekstury, wiec ich nie ruszamy
        if (!w.przedmioty || tryb == ModelTransformationMode.GUI || model.isBuiltin()) return dostawca;
        if (w.swiecenie && tryb.isFirstPerson()) generatory$oryginal = dostawca;
        return warstwa -> {
            if (warstwa.toString().contains("glint")) {
                return w.matowePrzedmioty || w.kryciePrzedmiotow < 100 ? Przedmioty.NIC : dostawca.getBuffer(warstwa);
            }
            RenderLayer nowa = w.kryciePrzedmiotow < 100
                    ? RenderLayer.getEntityTranslucent(SpriteAtlasTexture.BLOCK_ATLAS_TEXTURE) : warstwa;
            return new Przedmioty(dostawca.getBuffer(nowa));
        };
    }

    @Inject(method = RENDER, at = @At("TAIL"))
    private void generatory$poswiata(ItemStack stack, ModelTransformationMode tryb, boolean lewa,
            MatrixStack matrices, VertexConsumerProvider dostawca, int light, int overlay, BakedModel model,
            CallbackInfo ci) {
        if (generatory$oryginal instanceof VertexConsumerProvider.Immediate bufory) {
            bufory.draw(); // najpierw sam przedmiot, potem poswiata na nim
            Przedmioty.swiec(bufory.getBuffer(RenderLayer.getEyes(SpriteAtlasTexture.BLOCK_ATLAS_TEXTURE)));
            bufory.draw();
        }
        generatory$oryginal = null;
        Przedmioty.POSWIATA.clear();
    }

    @ModifyVariable(method = RENDER, at = @At("HEAD"), argsOnly = true, ordinal = 0)
    private int generatory$swiecenie(int light, ItemStack stack, ModelTransformationMode tryb) {
        Zapis.Wyglad w = Zapis.WYGLAD;
        return w.przedmioty && w.swiecenie && tryb != ModelTransformationMode.GUI ? 0xF000F0 : light;
    }
}
