package com.example.utilitypack.client;

import com.example.utilitypack.UtilityPack;
import com.example.utilitypack.entity.MimicKnight;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.resources.ResourceLocation;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Draws a Mimic Knight as its original player, skin and arm width included, in greyscale.
 * The grey copy of a skin is made once on the render thread from the loaded skin texture.
 */
public class MimicRenderer extends HumanoidMobRenderer<MimicKnight, PlayerModel<MimicKnight>> {
    private static final Map<UUID, ResourceLocation> GREY = new HashMap<>();
    private static final Map<UUID, Integer> TRIES = new HashMap<>();
    private final PlayerModel<MimicKnight> wide, slim;

    public MimicRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, new PlayerModel<>(ctx.bakeLayer(ModelLayers.PLAYER), false), 0.5f);
        wide = getModel();
        slim = new PlayerModel<>(ctx.bakeLayer(ModelLayers.PLAYER_SLIM), true);
    }

    @Override
    public void render(MimicKnight e, float yaw, float partial, PoseStack ps, MultiBufferSource buffers, int light) {
        PlayerInfo info = info(e);
        model = info != null && "slim".equals(info.getModelName()) ? slim : wide;
        model.rightArmPose = e.getMainHandItem().isEmpty() ? HumanoidModel.ArmPose.EMPTY : HumanoidModel.ArmPose.ITEM;
        super.render(e, yaw, partial, ps, buffers, light);
    }

    private static PlayerInfo info(MimicKnight e) {
        var conn = Minecraft.getInstance().getConnection();
        return conn == null || e.owner().isEmpty() ? null : conn.getPlayerInfo(e.owner().get());
    }

    @Override
    public ResourceLocation getTextureLocation(MimicKnight e) {
        if (e.owner().isEmpty()) return DefaultPlayerSkin.getDefaultSkin();
        UUID id = e.owner().get();
        ResourceLocation done = GREY.get(id);
        if (done != null) return done;
        PlayerInfo info = info(e);
        ResourceLocation skin = info != null ? info.getSkinLocation() : DefaultPlayerSkin.getDefaultSkin(id);
        // wait (up to ~10 s of frames) for the real skin to download before making the grey copy
        int tries = TRIES.merge(id, 1, Integer::sum);
        if (skin.equals(DefaultPlayerSkin.getDefaultSkin(id)) && tries < 600) return skin;
        ResourceLocation grey = greyCopy(id, skin);
        return grey != null ? grey : skin;
    }

    private static ResourceLocation greyCopy(UUID id, ResourceLocation skin) {
        try {
            RenderSystem.assertOnRenderThread();
            AbstractTexture tex = Minecraft.getInstance().getTextureManager().getTexture(skin);
            tex.bind();
            NativeImage img = new NativeImage(64, 64, false);
            img.downloadTexture(0, false);
            for (int y = 0; y < 64; y++) {
                for (int x = 0; x < 64; x++) {
                    int c = img.getPixelRGBA(x, y); // ABGR
                    int a = (c >>> 24) & 0xFF, b = (c >>> 16) & 0xFF, g = (c >>> 8) & 0xFF, r = c & 0xFF;
                    int l = (int) (0.3 * r + 0.59 * g + 0.11 * b);
                    l = Math.min(255, Math.max(0, (int) ((l - 128) * 1.15 + 120))); // a touch of contrast, a touch darker
                    img.setPixelRGBA(x, y, (a << 24) | (l << 16) | (l << 8) | l);
                }
            }
            ResourceLocation rl = new ResourceLocation(UtilityPack.MODID, "mimic/" + id.toString().toLowerCase());
            Minecraft.getInstance().getTextureManager().register(rl, new DynamicTexture(img));
            GREY.put(id, rl);
            return rl;
        } catch (Exception ex) {
            UtilityPack.LOGGER.warn("Couldn't make a grey mimic skin", ex);
            GREY.put(id, skin);
            return null;
        }
    }

    public static void clear() {
        GREY.clear();
        TRIES.clear();
    }
}
