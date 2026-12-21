package com.example.utilitypack.entity;

import com.example.utilitypack.UtilityPack;
import com.example.utilitypack.item.sword.DawnwalkerItem;
import com.example.utilitypack.item.sword.NightfallItem;
import net.minecraft.ChatFormatting;
import net.minecraft.advancements.Advancement;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.monster.WitherSkeleton;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.SmallFireball;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Kaelor, the First Sovereign. Sits on his throne until someone comes close. Only Dawnwalker and
 * Nightfall can wound him, and his Aegis switches between Dawn (Dawnwalker barely scratches him)
 * and Night (Nightfall barely scratches him), so it goes best with both blades in the room.
 */
public class FirstSovereign extends Monster {
    private static final EntityDataAccessor<Boolean> AWAKE = SynchedEntityData.defineId(FirstSovereign.class, EntityDataSerializers.BOOLEAN);
    /** 1 = Aegis of Dawn (resists Dawnwalker), 2 = Aegis of Night (resists Nightfall). */
    private static final EntityDataAccessor<Byte> AEGIS = SynchedEntityData.defineId(FirstSovereign.class, EntityDataSerializers.BYTE);

    private static final DustParticleOptions GOLD = new DustParticleOptions(new Vector3f(1f, 0.78f, 0.25f), 2f);
    private static final DustParticleOptions VIOLET = new DustParticleOptions(new Vector3f(0.55f, 0.2f, 0.9f), 2f);
    private static final DustParticleOptions EMBER = new DustParticleOptions(new Vector3f(1f, 0.35f, 0.1f), 1.6f);

    private final ServerBossEvent bar = new ServerBossEvent(Component.literal("Kaelor, the First Sovereign").withStyle(ChatFormatting.DARK_RED),
            BossEvent.BossBarColor.RED, BossEvent.BossBarOverlay.NOTCHED_10);
    private BlockPos home;
    private int state, stateTick, cooldown = 80, aegisTimer = 300, lonely;
    private boolean summoned50, summoned25, said75, said50, said25;
    private final Set<UUID> fighters = new HashSet<>();

    private static final int SLAM = 1, WAVE = 2, THORNS = 3, GRASP = 4;

    private static final class Wave {
        Vec3 pos;
        final Vec3 dir, side;
        int ticks;
        final boolean dawn;
        final Set<Integer> hit = new HashSet<>();

        Wave(Vec3 pos, Vec3 dir, boolean dawn) {
            this.pos = pos;
            this.dir = dir;
            this.side = new Vec3(-dir.z, 0, dir.x);
            this.ticks = 40;
            this.dawn = dawn;
        }
    }

    private final List<Wave> waves = new ArrayList<>();

    public FirstSovereign(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        this.xpReward = 500;
        this.setPersistenceRequired();
        bar.setVisible(false);
        bar.setDarkenScreen(true);
        setNoAi(true); // asleep on the throne until someone comes close
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 800)
                .add(Attributes.ARMOR, 12)
                .add(Attributes.ATTACK_DAMAGE, 14)
                .add(Attributes.MOVEMENT_SPEED, 0.27)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
                .add(Attributes.FOLLOW_RANGE, 64);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(AWAKE, false);
        entityData.define(AEGIS, (byte) 1);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.0, true));
        goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 32f));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, false));
    }

    public boolean isAwake() {
        return entityData.get(AWAKE);
    }

    public int aegis() {
        return entityData.get(AEGIS);
    }

    public void setHome(BlockPos p) {
        home = p;
    }

    @Override
    public boolean removeWhenFarAway(double d) {
        return false;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    // ------------------------------------------------------------------ damage rules

    @Override
    public boolean hurt(DamageSource src, float amount) {
        if (src.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return super.hurt(src, amount);
        if (level().isClientSide() || !isAwake()) return false;
        Entity e = src.getEntity();
        ItemStack s = e instanceof Player p ? p.getMainHandItem() : ItemStack.EMPTY;
        boolean dawn = s.getItem() instanceof DawnwalkerItem, night = s.getItem() instanceof NightfallItem;
        if (!dawn && !night) {
            deflect();
            if (e instanceof Player p) p.displayClientMessage(Component.literal("Only the blades that were his can wound him.")
                    .withStyle(ChatFormatting.DARK_RED, ChatFormatting.ITALIC), true);
            return false;
        }
        int a = aegis();
        if ((a == 1 && dawn) || (a == 2 && night)) {
            amount *= 0.25f;
            if (random.nextInt(3) == 0) deflect();
        }
        fighters.add(e.getUUID());
        return super.hurt(src, amount);
    }

    private void deflect() {
        if (level() instanceof ServerLevel l) {
            l.sendParticles(ParticleTypes.CRIT, getX(), getY(0.6), getZ(), 12, 0.6, 0.8, 0.6, 0.2);
            l.playSound(null, getX(), getY(), getZ(), SoundEvents.ANVIL_LAND, SoundSource.HOSTILE, 0.6f, 0.5f);
        }
    }

    @Override
    public boolean fireImmune() {
        return true;
    }

    @Override
    public boolean causeFallDamage(float d, float m, DamageSource s) {
        return false;
    }

    @Override
    public boolean doHurtTarget(Entity target) {
        boolean ok = super.doHurtTarget(target);
        if (ok && target instanceof LivingEntity le) {
            le.setSecondsOnFire(3);
            if (level() instanceof ServerLevel l) l.sendParticles(ParticleTypes.LAVA, le.getX(), le.getY(0.5), le.getZ(), 6, 0.3, 0.3, 0.3, 0);
        }
        return ok;
    }

    // ------------------------------------------------------------------ ticking

    @Override
    public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel l)) return;
        if (home == null) home = blockPosition();
        if (!isAwake()) {
            setDeltaMovement(Vec3.ZERO);
            setPos(home.getX() + 0.5, home.getY(), home.getZ() + 0.5);
            setYRot(0);
            yBodyRot = 0;
            yHeadRot = 0;
            if (tickCount % 20 == 0) {
                l.sendParticles(EMBER, getX(), getY(1.0), getZ(), 4, 0.5, 0.3, 0.5, 0);
                Player p = l.getNearestPlayer(this, 22);
                if (p != null && !p.isSpectator() && !p.isCreative()) awaken(l);
            }
        }
    }

    private void awaken(ServerLevel l) {
        entityData.set(AWAKE, true);
        setNoAi(false);
        bar.setVisible(true);
        heal(getMaxHealth());
        l.playSound(null, getX(), getY(), getZ(), SoundEvents.WITHER_SPAWN, SoundSource.HOSTILE, 3f, 0.6f);
        l.sendParticles(ParticleTypes.EXPLOSION_EMITTER, getX(), getY(1), getZ(), 1, 0, 0, 0, 0);
        for (ServerPlayer p : nearby(l, 96)) {
            p.connection.send(new ClientboundSetTitlesAnimationPacket(10, 60, 20));
            p.connection.send(new ClientboundSetSubtitleTextPacket(Component.literal("Kaelor of Aldmere").withStyle(ChatFormatting.GRAY)));
            p.connection.send(new ClientboundSetTitleTextPacket(Component.literal("THE FIRST SOVEREIGN").withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD)));
        }
        say(l, "Dawn. Night. I know those edges. I forged them.");
        say(l, "Did you think you were the first to carry them down here?");
    }

    private List<ServerPlayer> nearby(ServerLevel l, double r) {
        List<ServerPlayer> out = new ArrayList<>();
        for (ServerPlayer p : l.players()) if (p.distanceTo(this) < r) out.add(p);
        return out;
    }

    private void say(ServerLevel l, String text) {
        Component c = Component.literal("Kaelor: ").withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD)
                .append(Component.literal(text).withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
        for (ServerPlayer p : nearby(l, 128)) p.sendSystemMessage(c);
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        ServerLevel l = (ServerLevel) level();
        bar.setProgress(getHealth() / getMaxHealth());
        if (!isAwake()) return;

        // nobody left to fight: go back to sleep on the throne
        if (l.getNearestPlayer(this, 128) == null) {
            if (++lonely > 600) reset();
            return;
        }
        lonely = 0;
        float hp = getHealth() / getMaxHealth();
        boolean enraged = hp < 0.3f;

        // the Aegis
        if (--aegisTimer <= 0) {
            entityData.set(AEGIS, (byte) (aegis() == 1 ? 2 : 1));
            aegisTimer = enraged ? 200 : 300;
            boolean dawnShield = aegis() == 1;
            Component msg = Component.literal(dawnShield ? "\u2600 The Aegis of Dawn rises: only night cuts deep" : "\u263D The Aegis of Night rises: only dawn cuts deep")
                    .withStyle(dawnShield ? ChatFormatting.GOLD : ChatFormatting.LIGHT_PURPLE);
            for (ServerPlayer p : nearby(l, 96)) p.displayClientMessage(msg, true);
            l.playSound(null, getX(), getY(), getZ(), dawnShield ? SoundEvents.BEACON_ACTIVATE : SoundEvents.RESPAWN_ANCHOR_CHARGE, SoundSource.HOSTILE, 2f, 0.6f);
        }
        if (tickCount % 4 == 0) {
            double a = tickCount * 0.2;
            for (int i = 0; i < 6; i++) {
                double b = a + i * Math.PI / 3;
                l.sendParticles(aegis() == 1 ? GOLD : VIOLET, getX() + Math.cos(b) * 1.8, getY() + 2.5 + Math.sin(a + i) * 1.5, getZ() + Math.sin(b) * 1.8, 1, 0, 0, 0, 0);
            }
        }

        // story beats and reinforcements
        if (hp < 0.75f && !said75) {
            said75 = true;
            say(l, "Aldmere did not fall. I carried it down with me. Every street. Every bell.");
        }
        if (hp < 0.5f && !said50) {
            said50 = true;
            say(l, "Rise, my knights. Your King still has need of you.");
        }
        if (hp < 0.5f && !summoned50) {
            summoned50 = true;
            summon(l, 3);
        }
        if (hp < 0.25f && !said25) {
            said25 = true;
            say(l, "Together...? They were never meant to be held together again. Not by anyone but me.");
        }
        if (hp < 0.25f && !summoned25) {
            summoned25 = true;
            summon(l, 4);
        }

        tickWaves(l);

        // special attacks
        LivingEntity target = getTarget();
        if (state == 0) {
            if (target != null && --cooldown <= 0) {
                int[] pool = hp < 0.6f ? new int[]{SLAM, WAVE, THORNS, GRASP} : new int[]{SLAM, WAVE, THORNS};
                state = pool[random.nextInt(pool.length)];
                stateTick = 0;
            }
            return;
        }
        stateTick++;
        switch (state) {
            case SLAM -> slam(l, target);
            case WAVE -> wave(l, target, enraged);
            case THORNS -> thorns(l, target, enraged);
            case GRASP -> grasp(l);
            default -> state = 0;
        }
    }

    private void endAttack(int base) {
        state = 0;
        cooldown = base + random.nextInt(40) - (getHealth() / getMaxHealth() < 0.3f ? 30 : 0);
    }

    private void slam(ServerLevel l, LivingEntity target) {
        if (stateTick == 1) {
            Vec3 to = target == null ? Vec3.ZERO : target.position().subtract(position());
            Vec3 flat = new Vec3(to.x, 0, to.z);
            if (flat.lengthSqr() > 1e-3) flat = flat.normalize().scale(Math.min(1.2, flat.length() * 0.08));
            setDeltaMovement(flat.x, 1.15, flat.z);
            hasImpulse = true;
            l.playSound(null, getX(), getY(), getZ(), SoundEvents.RAVAGER_ROAR, SoundSource.HOSTILE, 2f, 0.5f);
        }
        if (stateTick > 4 && !onGround()) {
            // warning ring where he will land
            Vec3 c = position();
            for (int i = 0; i < 20; i++) {
                double a = i * Math.PI / 10;
                l.sendParticles(ParticleTypes.FLAME, c.x + Math.cos(a) * 7, c.y - 0.5, c.z + Math.sin(a) * 7, 1, 0, 0.2, 0, 0);
            }
        }
        if (stateTick > 8 && onGround()) {
            Vec3 c = position();
            for (LivingEntity e : l.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(7, 2, 7), x -> x != this && !(x instanceof WitherSkeleton))) {
                double d = e.distanceTo(this);
                if (d > 7.5) continue;
                e.hurt(damageSources().mobAttack(this), 12f);
                e.setSecondsOnFire(3);
                Vec3 away = e.position().subtract(c).multiply(1, 0, 1).normalize();
                e.setDeltaMovement(away.scale(1.4).add(0, 0.6, 0));
                e.hurtMarked = true;
            }
            for (int r = 2; r <= 7; r++) {
                for (int i = 0; i < r * 8; i++) {
                    double a = i * Math.PI * 2 / (r * 8);
                    l.sendParticles(ParticleTypes.LAVA, c.x + Math.cos(a) * r, c.y + 0.2, c.z + Math.sin(a) * r, 1, 0, 0, 0, 0);
                }
            }
            l.sendParticles(ParticleTypes.EXPLOSION_EMITTER, c.x, c.y, c.z, 1, 0, 0, 0, 0);
            l.playSound(null, c.x, c.y, c.z, SoundEvents.GENERIC_EXPLODE, SoundSource.HOSTILE, 3f, 0.5f);
            endAttack(90);
        }
        if (stateTick > 80) endAttack(60);
    }

    private void wave(ServerLevel l, LivingEntity target, boolean enraged) {
        if (stateTick < 20) {
            l.sendParticles(aegis() == 1 ? GOLD : VIOLET, getX(), getY(1.0), getZ(), 6, 1.2, 0.6, 1.2, 0);
            if (stateTick == 1) l.playSound(null, getX(), getY(), getZ(), SoundEvents.WARDEN_SONIC_CHARGE, SoundSource.HOSTILE, 2f, 0.7f);
            return;
        }
        if (target != null) {
            Vec3 dir = target.position().subtract(position()).multiply(1, 0, 1);
            dir = dir.lengthSqr() < 1e-3 ? getLookAngle().multiply(1, 0, 1).normalize() : dir.normalize();
            int n = enraged ? 3 : 1;
            for (int i = 0; i < n; i++) {
                double a = (i - (n - 1) / 2.0) * 0.45;
                Vec3 d = new Vec3(dir.x * Math.cos(a) - dir.z * Math.sin(a), 0, dir.x * Math.sin(a) + dir.z * Math.cos(a));
                waves.add(new Wave(position().add(d.scale(1.5)).add(0, 0.3, 0), d, (i + tickCount) % 2 == 0));
            }
            l.playSound(null, getX(), getY(), getZ(), SoundEvents.WARDEN_SONIC_BOOM, SoundSource.HOSTILE, 2f, 0.6f);
        }
        endAttack(70);
    }

    /** Low crescents along the floor: jump over them. */
    private void tickWaves(ServerLevel l) {
        Iterator<Wave> it = waves.iterator();
        while (it.hasNext()) {
            Wave w = it.next();
            if (--w.ticks < 0) {
                it.remove();
                continue;
            }
            w.pos = w.pos.add(w.dir.scale(0.9));
            AABB box = new AABB(w.pos.add(w.side.scale(4)), w.pos.subtract(w.side.scale(4))).inflate(0.4, 0.5, 0.4);
            for (LivingEntity e : l.getEntitiesOfClass(LivingEntity.class, box, x -> x != this && !(x instanceof WitherSkeleton))) {
                if (!w.hit.add(e.getId())) continue;
                if (e.getY() > w.pos.y + 0.9) continue; // jumped it
                e.hurt(damageSources().indirectMagic(this, this), 10f);
                e.setDeltaMovement(w.dir.scale(0.9).add(0, 0.4, 0));
                e.hurtMarked = true;
            }
            for (int i = -12; i <= 12; i++) {
                double f = i / 12.0;
                Vec3 q = w.pos.add(w.side.scale(f * 4)).add(w.dir.scale(-0.8 * f * f));
                l.sendParticles(w.dawn ? GOLD : VIOLET, q.x, q.y + 0.2, q.z, 1, 0, 0.1, 0, 0);
            }
        }
    }

    private void thorns(ServerLevel l, LivingEntity target, boolean enraged) {
        if (target == null) {
            endAttack(40);
            return;
        }
        if (stateTick % 3 == 0) {
            Vec3 from = position().add(0, getBbHeight() * 0.85, 0);
            Vec3 to = target.position().add(0, 1, 0).subtract(from);
            Vec3 spread = new Vec3(random.nextGaussian() * 0.12, random.nextGaussian() * 0.05, random.nextGaussian() * 0.12);
            Vec3 v = to.normalize().add(spread);
            SmallFireball fb = new SmallFireball(l, this, v.x, v.y, v.z);
            fb.setPos(from.x, from.y, from.z);
            l.addFreshEntity(fb);
            l.playSound(null, getX(), getY(), getZ(), SoundEvents.BLAZE_SHOOT, SoundSource.HOSTILE, 1f, 0.6f);
        }
        if (stateTick > (enraged ? 36 : 24)) endAttack(70);
    }

    private void grasp(ServerLevel l) {
        if (stateTick < 30) {
            for (ServerPlayer p : nearby(l, 24)) {
                Vec3 pull = position().subtract(p.position()).normalize().scale(0.12);
                p.setDeltaMovement(p.getDeltaMovement().add(pull.x, 0, pull.z));
                p.hurtMarked = true;
                if (stateTick % 3 == 0) {
                    Vec3 m = p.position().add(position()).scale(0.5);
                    l.sendParticles(EMBER, m.x, m.y + 1, m.z, 2, 0.3, 0.3, 0.3, 0);
                }
            }
            if (stateTick == 1) {
                l.playSound(null, getX(), getY(), getZ(), SoundEvents.SCULK_SHRIEKER_SHRIEK, SoundSource.HOSTILE, 2f, 0.5f);
                say(l, "Kneel.");
            }
            return;
        }
        for (LivingEntity e : l.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(5.5), x -> x != this && !(x instanceof WitherSkeleton))) {
            e.hurt(damageSources().mobAttack(this), 9f);
            Vec3 away = e.position().subtract(position()).multiply(1, 0, 1).normalize();
            e.setDeltaMovement(away.scale(2.0).add(0, 0.7, 0));
            e.hurtMarked = true;
        }
        l.sendParticles(ParticleTypes.FLASH, getX(), getY(1), getZ(), 1, 0, 0, 0, 0);
        l.sendParticles(ParticleTypes.SONIC_BOOM, getX(), getY(0.4), getZ(), 6, 2.5, 0.2, 2.5, 0);
        l.playSound(null, getX(), getY(), getZ(), SoundEvents.GENERIC_EXPLODE, SoundSource.HOSTILE, 2f, 0.7f);
        endAttack(80);
    }

    private void summon(ServerLevel l, int n) {
        for (int i = 0; i < n; i++) {
            WitherSkeleton k = EntityType.WITHER_SKELETON.create(l);
            if (k == null) continue;
            double a = i * Math.PI * 2 / n;
            k.moveTo(getX() + Math.cos(a) * 5, getY(), getZ() + Math.sin(a) * 5, random.nextFloat() * 360, 0);
            k.setCustomName(Component.literal("Hollow Knight").withStyle(ChatFormatting.DARK_GRAY));
            k.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));
            k.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.NETHERITE_HELMET));
            k.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.CHAINMAIL_CHESTPLATE));
            k.setDropChance(EquipmentSlot.HEAD, 0);
            k.setDropChance(EquipmentSlot.CHEST, 0);
            k.setDropChance(EquipmentSlot.MAINHAND, 0);
            k.setPersistenceRequired();
            l.addFreshEntity(k);
            l.sendParticles(ParticleTypes.LARGE_SMOKE, k.getX(), k.getY() + 1, k.getZ(), 20, 0.3, 0.6, 0.3, 0.02);
        }
        l.playSound(null, getX(), getY(), getZ(), SoundEvents.WITHER_SKELETON_AMBIENT, SoundSource.HOSTILE, 2f, 0.5f);
    }

    private void reset() {
        entityData.set(AWAKE, false);
        setNoAi(true);
        bar.setVisible(false);
        setHealth(getMaxHealth());
        setTarget(null);
        state = 0;
        waves.clear();
        summoned50 = summoned25 = said75 = said50 = said25 = false;
        fighters.clear();
        lonely = 0;
        if (home != null) moveTo(home.getX() + 0.5, home.getY(), home.getZ() + 0.5, 0, 0);
    }

    // ------------------------------------------------------------------ death

    @Override
    public void die(DamageSource src) {
        super.die(src);
        if (!(level() instanceof ServerLevel l)) return;
        say(l, "Then let it end here. The throne is empty.");
        Advancement adv = l.getServer().getAdvancements().getAdvancement(new ResourceLocation(UtilityPack.MODID, "first_sovereign"));
        for (ServerPlayer p : nearby(l, 128)) {
            if (adv != null) p.getAdvancements().award(adv, "won");
            ItemStack bk = history();
            if (!p.getInventory().add(bk)) p.drop(bk, false);
            p.connection.send(new ClientboundSetTitlesAnimationPacket(10, 80, 30));
            p.connection.send(new ClientboundSetSubtitleTextPacket(Component.literal("Nobody has to fall.").withStyle(ChatFormatting.GRAY)));
            p.connection.send(new ClientboundSetTitleTextPacket(Component.literal("THE THRONE IS EMPTY").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD)));
            p.displayClientMessage(Component.literal("The altar at the hall's entrance will take you home.").withStyle(ChatFormatting.GRAY), false);
        }
        l.playSound(null, getX(), getY(), getZ(), SoundEvents.WITHER_DEATH, SoundSource.HOSTILE, 3f, 0.5f);
        // what the Usurper would need
        spawnAtLocation(new ItemStack(com.example.utilitypack.registry.ModItems.SOVEREIGN_EMBER.get()));
        // his knights fall with him
        for (WitherSkeleton k : l.getEntitiesOfClass(WitherSkeleton.class, getBoundingBox().inflate(96))) {
            if (k.hasCustomName()) k.kill();
        }
    }

    @Override
    protected void tickDeath() {
        deathTime++;
        if (level() instanceof ServerLevel l) {
            l.sendParticles(deathTime % 2 == 0 ? GOLD : VIOLET, getX(), getY() + random.nextDouble() * getBbHeight(), getZ(), 8, 0.8, 0.5, 0.8, 0);
            l.sendParticles(ParticleTypes.ASH, getX(), getY(1), getZ(), 20, 1, 1.5, 1, 0);
            if (deathTime == 60) {
                l.sendParticles(ParticleTypes.EXPLOSION_EMITTER, getX(), getY(0.5), getZ(), 2, 0.5, 0.5, 0.5, 0);
                l.sendParticles(ParticleTypes.END_ROD, getX(), getY(0.5), getZ(), 120, 0.5, 1.5, 0.5, 0.4);
            }
        }
        if (deathTime >= 60 && !level().isClientSide()) remove(RemovalReason.KILLED);
    }

    private static ItemStack history() {
        ItemStack bk = new ItemStack(Items.WRITTEN_BOOK);
        CompoundTag t = bk.getOrCreateTag();
        t.putString("title", "The True History");
        t.putString("author", "Kaelor, the First Sovereign");
        t.putBoolean("resolved", true);
        ListTag pages = new ListTag();
        for (String s : HISTORY) pages.add(StringTag.valueOf(Component.Serializer.toJson(Component.literal(s))));
        t.put("pages", pages);
        return bk;
    }

    private static final String[] HISTORY = {
            "You have heard that my knights broke Equinox on the steps to stop me.\n\nThey did not. I did.",
            "The Underthrone does not let its king leave. It needed a crown; I needed a way out. So I split the blade in two and threw the halves into the world.",
            "Dawnwalker. Nightfall. Each remembers the other, and each blames the other for the breaking. Whoever carries them was always meant to fight.",
            "Every duel fed the throne. Every winner walked a little closer to this room. I waited for the strongest of you.",
            "I never imagined you would come together.\n\nDawn and night, side by side, as they were in my hand before I was a fool.",
            "Then let it end here. The throne is empty.\n\nOne light remains. One darkness remains. And for once, nobody has to fall."
    };

    // ------------------------------------------------------------------ boss bar + save

    @Override
    public void startSeenByPlayer(ServerPlayer p) {
        super.startSeenByPlayer(p);
        bar.addPlayer(p);
    }

    @Override
    public void stopSeenByPlayer(ServerPlayer p) {
        super.stopSeenByPlayer(p);
        bar.removePlayer(p);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (home != null) tag.putLong("Home", home.asLong());
        tag.putBoolean("Awake", isAwake());
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("Home")) home = BlockPos.of(tag.getLong("Home"));
        // he always wakes fresh: a reload puts him back on the throne
        entityData.set(AWAKE, false);
        setNoAi(true);
        if (hasCustomName()) bar.setName(getDisplayName());
    }

    public static boolean isBoss(Entity e) {
        return e instanceof FirstSovereign;
    }
}
