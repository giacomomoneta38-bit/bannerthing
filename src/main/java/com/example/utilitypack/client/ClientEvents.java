package com.example.utilitypack.client;

import com.example.utilitypack.UtilityPack;
import com.example.utilitypack.net.Net;
import com.example.utilitypack.registry.ModSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.resources.sounds.TickableSoundInstance;
import net.minecraft.sounds.SoundSource;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.ComputeFovModifierEvent;
import net.minecraftforge.client.event.InputEvent;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import com.example.utilitypack.registry.ModEnchantments;
import net.minecraftforge.client.event.RenderGuiEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.client.event.sound.PlaySoundEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Forge-bus client events. */
@Mod.EventBusSubscriber(modid = UtilityPack.MODID, value = Dist.CLIENT)
public final class ClientEvents {
    private ClientEvents() {}

    /** Ticks left in your own Jarona windup (from the server's flash). */
    public static int jaronaWindup;

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (event.phase == TickEvent.Phase.START) {
            ClientTimeSlow.tick();
            ClientPackets.tickDash();
            // during your own Jarona windup, left-click calls it off ("ja kidding!")
            if (jaronaWindup > 0) jaronaWindup--;
            if (mc.player != null && mc.screen == null && jaronaWindup > 0
                    && mc.player.getMainHandItem().getItem() instanceof com.example.utilitypack.item.JaronaItem) {
                boolean cancel = false;
                while (mc.options.keyAttack.consumeClick()) cancel = true;
                if (cancel) {
                    Net.CHANNEL.sendToServer(new Net.JaronaCancel());
                    jaronaWindup = 0;
                }
            }
            WebClient.tickStart();
            // on Lancer's bike right-click honks (before vanilla gets to use the click)
            if (mc.player != null && mc.screen == null && mc.player.getVehicle() instanceof com.example.utilitypack.entity.LancerBike) {
                boolean honk = false;
                while (mc.options.keyUse.consumeClick()) honk = true;
                if (honk) Net.CHANNEL.sendToServer(new Net.BikeHonk());
            }
            return;
        }
        while (ClientSetup.SANDEVISTAN_KEY.consumeClick()) {
            if (mc.player != null) Net.CHANNEL.sendToServer(new Net.ToggleSandy());
        }
        Afterimages.tick();
        ScreenFx.tick();
        ClientPackets.tickParry();
        ClientPackets.tickFinalRide();
        HoloMessages.tick();
        Cinematics.tick();
        OmegaClient.tick();
        RainBootsClient.tick();
        JuggernautClient.tick();
        EvilMessage.tick();
        WorldMusic.tick();
        HowCuteClient.tick();
        CyberClient.tick();
        SwordClient.tick();
        RoaringClient.tick();
        SongLyrics.tick();
        SnowgraveClient.tick();
        PartyClient.tick();
        JetsClient.tick();
        WebClient.tick();
        GravityClient.tick();
        for (int i = 0; i < ClientSetup.USURPER_KEYS.length; i++) {
            while (ClientSetup.USURPER_KEYS[i].consumeClick()) {
                if (mc.player != null && com.example.utilitypack.roaring.RoaringShared.isRevealedUsurper(mc.player))
                    Net.CHANNEL.sendToServer(new Net.UsurperPower((byte) i));
            }
        }
        NightFx.tick();
        while (ClientSetup.SWORD_ULTIMATE.consumeClick()) {
            if (mc.player != null && (mc.player.getMainHandItem().getItem() instanceof com.example.utilitypack.item.sword.LegendSword
                    || mc.player.getMainHandItem().getItem() instanceof com.example.utilitypack.item.sword.ChronosItem))
                Net.CHANNEL.sendToServer(new Net.SwordKey());
        }
        HealNumbers.tick();
    }

    @SubscribeEvent
    public static void onRenderLevel(RenderLevelStageEvent event) {
        if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_SKY) {
            SwordClient.renderSky(event.getPoseStack(), event.getCamera(), event.getPartialTick());
            RoaringClient.renderSky(event.getPoseStack(), event.getCamera(), event.getPartialTick());
        }
        if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_PARTICLES) {
            SwordClient.renderWorld(event.getPoseStack(), event.getCamera(), event.getPartialTick());
            Afterimages.render(event.getPoseStack(), event.getCamera(), event.getPartialTick());
            HealNumbers.render(event.getPoseStack(), event.getCamera(), event.getPartialTick());
            ScarfClient.render(event.getPoseStack(), event.getCamera(), event.getPartialTick());
            SnowgraveClient.renderWorld(event.getPoseStack(), event.getCamera(), event.getPartialTick());
            WebClient.render(event.getPoseStack(), event.getCamera(), event.getPartialTick());
            CyberClient.renderCamo(event.getPoseStack(), event.getCamera(), event.getPartialTick());
            CyberClient.renderScan(event.getPoseStack(), event.getCamera(), event.getPartialTick());
        }
    }

    @SubscribeEvent
    public static void onGuiPre(RenderGuiEvent.Pre event) {
        ScreenFx.render(event.getPartialTick());
        NightFx.render(event.getPartialTick());
    }

    @SubscribeEvent
    public static void onGuiPost(RenderGuiEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        int w = event.getWindow().getGuiScaledWidth(), h = event.getWindow().getGuiScaledHeight();
        float f = ClientPackets.flash(event.getPartialTick());
        if (mc.player != null && Afterimages.flashing(mc.player.getId())) f = Math.max(f, 0.3f);
        if (f > 0.01f) {
            int a = (int) (Math.min(1f, f) * 170);
            event.getGuiGraphics().fill(0, 0, w, h, (a << 24) | 0xFFFFFF);
        }
        XrayClient.render(event.getGuiGraphics(), w, h, event.getPartialTick());
        SwordClient.renderHud(event.getGuiGraphics(), w, h, event.getPartialTick());
        SnowgraveClient.renderHud(event.getGuiGraphics(), w, h, event.getPartialTick());
        PartyClient.renderHud(event.getGuiGraphics(), w, h, event.getPartialTick());
        JetsClient.renderHud(event.getGuiGraphics(), w, h, event.getPartialTick());
        RoaringClient.renderHud(event.getGuiGraphics(), w, h, event.getPartialTick());
        SongLyrics.render(event.getGuiGraphics(), w, h);
        CyberClient.renderScanHud(event.getGuiGraphics(), w, h, event.getPartialTick());
        JuggernautClient.render(event.getGuiGraphics(), w, event.getPartialTick());
        HoloMessages.render(event.getGuiGraphics(), event.getPartialTick());
        EvilMessage.render(event.getGuiGraphics(), w, h, event.getPartialTick());
        HowCuteClient.render(event.getGuiGraphics(), w, h, event.getPartialTick());
        ClientPackets.renderFinalRide(event.getGuiGraphics(), w, h, event.getPartialTick());
        Cinematics.render(event.getGuiGraphics(), w, h, event.getPartialTick());
    }

    /** Right-click with a Parry sword: ask the server for a window, whatever you're aiming at. */
    @SubscribeEvent
    public static void onUseKey(InputEvent.InteractionKeyMappingTriggered event) {
        // web shooters: the buttons are for swinging, never for using, placing or breaking
        if ((event.isUseItem() && WebClient.holdingAny()) || (event.isAttack() && WebClient.holdingDual())) {
            event.setCanceled(true);
            event.setSwingHand(false);
            return;
        }
        if (!event.isUseItem() || event.getHand() != InteractionHand.MAIN_HAND) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        ItemStack stack = mc.player.getMainHandItem();
        // Mantis Blades out: empty-hand right-click (not sneaking) pounces
        if (stack.isEmpty() && !mc.player.isShiftKeyDown() && CyberClient.bladesOut(mc.player)) {
            Net.CHANNEL.sendToServer(new Net.MantisLeap());
            return;
        }
        // Red Scarf whip: sneak + right-click with an empty hand while wearing it
        if (stack.isEmpty() && mc.player.isShiftKeyDown() && com.example.utilitypack.module.Scarf.holding(mc.player)) {
            Net.CHANNEL.sendToServer(new Net.WhipRequest());
            return;
        }
        if (stack.getItem() instanceof SwordItem
                && EnchantmentHelper.getTagEnchantmentLevel(ModEnchantments.PARRY.get(), stack) > 0) {
            Net.CHANNEL.sendToServer(new Net.ParryRequest());
        }
    }

    /** Mantis Blades in first person. */
    @SubscribeEvent
    public static void onArm(net.minecraftforge.client.event.RenderArmEvent event) {
        CyberClient.firstPerson(event.getPoseStack(), event.getMultiBufferSource(), event.getPackedLight(), event.getPlayer(), event.getArm());
    }

    /** Optical Camo: hide the cloaked player's real model (the shimmer is drawn separately). */
    @SubscribeEvent
    public static void onRenderPlayer(net.minecraftforge.client.event.RenderPlayerEvent.Pre event) {
        if (CyberClient.camo(event.getEntity())) {
            event.setCanceled(true);
            return;
        }
        GravityClient.preRender(event.getEntity(), event.getPoseStack(), event.getPartialTick());
    }

    @SubscribeEvent
    public static void onRenderPlayerPost(net.minecraftforge.client.event.RenderPlayerEvent.Post event) {
        GravityClient.postRender(event.getEntity(), event.getPoseStack());
    }

    @SubscribeEvent
    public static void onMoveInput(net.minecraftforge.client.event.MovementInputUpdateEvent event) {
        GravityClient.input(event.getInput());
    }

    @SubscribeEvent
    public static void onCameraAngles(net.minecraftforge.client.event.ViewportEvent.ComputeCameraAngles event) {
        float[] a = GravityClient.cameraAngles((float) event.getPartialTick());
        if (a == null) return;
        event.setYaw(a[0]);
        event.setPitch(a[1]);
        event.setRoll(a[2]);
    }

    @SubscribeEvent
    public static void onFov(ComputeFovModifierEvent event) {
        float k = ScreenFx.fovFactor(Minecraft.getInstance().getFrameTime());
        if (k != 1f) event.setNewFovModifier(event.getNewFovModifier() * k);
    }

    @SubscribeEvent
    public static void onSound(PlaySoundEvent event) {
        SoundInstance s = event.getSound();
        if (s == null) return;
        if (Cinematics.blocksSound(s.getLocation())
                || ClientPackets.muting() && !s.getLocation().equals(ModSounds.PARRY_HIT.getId())) {
            event.setSound(null);
            return;
        }
        double slow = ClientTimeSlow.localSlow();
        if (slow <= 0 || s.isLooping() || s instanceof TickableSoundInstance) return;
        if (s.getLocation().getNamespace().equals(UtilityPack.MODID)) return;
        SoundSource src = s.getSource();
        if (src == SoundSource.MASTER || src == SoundSource.MUSIC || src == SoundSource.RECORDS || src == SoundSource.AMBIENT) return;
        event.setSound(new PitchedSound(s, (float) Math.max(0.55, 1.0 - 0.5 * slow)));
    }

    @SubscribeEvent
    public static void onRespawnOrDimension(ClientPlayerNetworkEvent.Clone event) {
        ClientTimeSlow.clear();
        Afterimages.clear();
        Cinematics.reset();
        OmegaClient.clear();
        MusicClient.clear();
        ScarfClient.clear();
        JuggernautClient.clear();
        EvilMessage.clear();
        WorldMusic.stopNow();
        HowCuteClient.clear();
        CyberClient.clear();
    }

    @SubscribeEvent
    public static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        ClientTimeSlow.clear();
        Afterimages.clear();
        ScreenFx.reset();
        NightFx.reset();
        SwordClient.reset();
        RoaringClient.reset();
        SnowgraveClient.reset();
        PartyClient.reset();
        JetsClient.reset();
        WebClient.reset();
        GravityClient.reset();
        MimicRenderer.clear();
        ClientPackets.reset();
        HoloMessages.clear();
        Cinematics.reset();
        OmegaClient.clear();
        MusicClient.clear();
        ScarfClient.clear();
        JuggernautClient.clear();
        EvilMessage.clear();
        WorldMusic.stopNow();
        HowCuteClient.clear();
        CyberClient.clear();
        HealNumbers.clear();
        MusicClient.clear();
        ScarfClient.clear();
        JuggernautClient.clear();
        EvilMessage.clear();
        WorldMusic.stopNow();
        HowCuteClient.clear();
        CyberClient.clear();
    }
}
