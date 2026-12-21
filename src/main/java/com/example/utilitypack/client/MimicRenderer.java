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
        ResourceLocation rl = GreySkins.get(skin);
        GREY.put(id, rl);
        return rl;
    }

    public static void clear() {
        GreySkins.clear();
        GREY.clear();
        TRIES.clear();
    }
}
