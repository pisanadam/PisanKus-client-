package com.pisankus.glass.mc;

import com.pisankus.glass.model.Lang;
import com.pisankus.glass.model.hud.Facts;
import com.pisankus.glass.model.hud.Hud;
import com.pisankus.glass.model.hud.Meter;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.LightLayer;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Reads what the HUD shows out of the game. */
public final class GameFacts implements Facts {
    private final Minecraft minecraft = Minecraft.getInstance();
    private final Map<String, ItemStack> items = new HashMap<>();
    private final Map<Item, Integer> counts = new HashMap<>();
    private int healing;

    /** Looks through what the player carries. Once a tick is enough for that. */
    void tick() {
        counts.clear();
        healing = 0;
        boolean names = Hud.CHANGES.on();
        Map<String, Integer> carried = names ? new LinkedHashMap<>() : null;
        for (int slot = 0; slot <= 40; slot++) {
            ItemStack stack = minecraft.player.getInventory().getItem(slot);
            if (stack.isEmpty()) continue;
            counts.merge(stack.getItem(), stack.getCount(), Integer::sum);
            if (heals(stack)) healing += stack.getCount();
            if (names) carried.merge(stack.getHoverName().getString(), stack.getCount(), Integer::sum);
        }
        // What the player drags about in a chest is neither gained nor lost.
        if (minecraft.gui.screen() == null) Meter.carries(carried);
    }

    private static boolean heals(ItemStack stack) {
        if (stack.getItem() != Items.POTION && stack.getItem() != Items.SPLASH_POTION) return false;
        //? >=1.20.5
        var contents = stack.get(net.minecraft.core.component.DataComponents.POTION_CONTENTS);
        if (contents == null) return false;
        Iterable<MobEffectInstance> effects = contents.getAllEffects();
        //? else
        //~ Iterable<MobEffectInstance> effects = net.minecraft.world.item.alchemy.PotionUtils.getMobEffects(stack);
        //? end
        for (MobEffectInstance effect : effects) {
            //? >=1.21.5
            if (effect.getEffect() == MobEffects.INSTANT_HEALTH) return true;
            //? else
            //~ if (effect.getEffect() == MobEffects.HEAL) return true;
            //? end
        }
        return false;
    }

    private static Piece piece(ItemStack stack) {
        if (stack.isEmpty()) return null;
        int max = stack.isDamageableItem() ? stack.getMaxDamage() : 0;
        return new Piece(stack, stack.getCount(), max - stack.getDamageValue(), max);
    }

    private Piece slot(int slot) {
        return piece(minecraft.player.getInventory().getItem(slot));
    }

    private BlockPos feet() {
        return minecraft.player.blockPosition();
    }

    @Override
    public int fps() {
        //? >=1.18
        return minecraft.getFps();
        //? else
        //~ String text = minecraft.fpsString;
        //~ int end = text.indexOf(' ');
        //~ return end <= 0 ? 0 : Integer.parseInt(text.substring(0, end));
        //? end
    }

    @Override
    public int ping() {
        if (minecraft.isLocalServer() || minecraft.getConnection() == null) return -1;
        PlayerInfo info = minecraft.getConnection().getPlayerInfo(minecraft.player.getUUID());
        return info == null ? -1 : info.getLatency();
    }

    @Override
    public String server() {
        ServerData server = minecraft.getCurrentServer();
        return minecraft.isLocalServer() || server == null ? null : server.ip;
    }

    @Override
    public int players() {
        return minecraft.getConnection() == null ? 0 : minecraft.getConnection().getOnlinePlayers().size();
    }

    @Override
    public double x() {
        return minecraft.player.getX();
    }

    @Override
    public double y() {
        return minecraft.player.getY();
    }

    @Override
    public double z() {
        return minecraft.player.getZ();
    }

    @Override
    public float yaw() {
        return turn(minecraft.player);
    }

    static float turn(net.minecraft.world.entity.Entity entity) {
        //? >=1.17
        return entity.getYRot();
        //? else
        //~ return entity.yRot;
        //? end
    }

    @Override
    public float pitch() {
        //? >=1.17
        return minecraft.player.getXRot();
        //? else
        //~ return minecraft.player.xRot;
        //? end
    }

    @Override
    public String biome() {
        //? >=1.18.2
        Identifier id = minecraft.level.getBiome(feet()).unwrapKey().map(key -> key.identifier()).orElse(null);
        //? else
        //~ Identifier id = minecraft.level.registryAccess().registryOrThrow(net.minecraft.core.Registry.BIOME_REGISTRY).getKey(minecraft.level.getBiome(feet()));
        //? end
        return id == null ? "?" : Lang.or("biome." + id.getNamespace() + "." + id.getPath().replace('/', '.'), id.getPath().replace('_', ' '));
    }

    @Override
    public String dimension() {
        return minecraft.level.dimension().identifier().getPath();
    }

    @Override
    public long day() {
        return minecraft.level.getOverworldClockTime() / 24000;
    }

    @Override
    public List<Piece> armor() {
        List<Piece> worn = new ArrayList<>(4);
        for (int slot = 39; slot >= 36; slot--) worn.add(slot(slot));
        return worn;
    }

    @Override
    public List<Piece> hands() {
        List<Piece> held = new ArrayList<>(2);
        held.add(piece(minecraft.player.getMainHandItem()));
        held.add(slot(40));
        return held;
    }

    @Override
    public List<Effect> effects() {
        List<Effect> all = new ArrayList<>();
        for (MobEffectInstance effect : minecraft.player.getActiveEffects()) {
            //? >=1.20.5
            var kind = effect.getEffect().value();
            //? else
            //~ var kind = effect.getEffect();
            //? end
            //? >=1.19.4
            boolean endless = effect.isInfiniteDuration();
            //? else
            //~ boolean endless = effect.getDuration() > 32000;
            //? end
            all.add(new Effect(effect, kind.getDisplayName().getString(), effect.getAmplifier(), endless ? -1 : effect.getDuration(), kind.isBeneficial()));
        }
        return all;
    }

    @Override
    public int count(String id) {
        if (id.equals("potion")) return healing;
        ItemStack stack = (ItemStack) item(id);
        return stack == null ? 0 : counts.getOrDefault(stack.getItem(), 0);
    }

    @Override
    public Object item(String id) {
        return items.computeIfAbsent(id, name -> {
            Identifier key = Identifier.withDefaultNamespace(name);
            return BuiltInRegistries.ITEM.containsKey(key) ? new ItemStack(BuiltInRegistries.ITEM.getValue(key)) : ItemStack.EMPTY;
        }) == ItemStack.EMPTY ? null : items.get(id);
    }

    @Override
    public List<Piece> inventory() {
        List<Piece> bag = new ArrayList<>(27);
        for (int slot = 9; slot < 36; slot++) bag.add(slot(slot));
        return bag;
    }

    private KeyMapping mapping(Key key) {
        return switch (key) {
            case FORWARD -> minecraft.options.keyUp;
            case BACK -> minecraft.options.keyDown;
            case LEFT -> minecraft.options.keyLeft;
            case RIGHT -> minecraft.options.keyRight;
            case JUMP -> minecraft.options.keyJump;
            case SNEAK -> minecraft.options.keyShift;
            case SPRINT -> minecraft.options.keySprint;
            case ATTACK -> minecraft.options.keyAttack;
            case USE -> minecraft.options.keyUse;
        };
    }

    @Override
    public boolean down(Key key) {
        return mapping(key).isDown();
    }

    @Override
    public String keyName(Key key) {
        return mapping(key).getTranslatedKeyMessage().getString().toUpperCase(java.util.Locale.ROOT);
    }

    @Override
    public boolean sprinting() {
        return minecraft.player.isSprinting();
    }

    @Override
    public boolean sneaking() {
        return minecraft.player.isShiftKeyDown();
    }

    @Override
    public int level() {
        return minecraft.player.experienceLevel;
    }

    @Override
    public float progress() {
        return minecraft.player.experienceProgress;
    }

    @Override
    public float saturation() {
        return minecraft.player.getFoodData().getSaturationLevel();
    }

    @Override
    public float strength() {
        return minecraft.player.getAttackStrengthScale(0);
    }

    @Override
    public int light() {
        return minecraft.level.getBrightness(LightLayer.BLOCK, feet());
    }

    @Override
    public List<String> packs() {
        List<String> names = new ArrayList<>();
        for (Pack pack : minecraft.getResourcePackRepository().getSelectedPacks()) {
            // The game itself and mods are packs too; the player chose only those that are files.
            if (pack.getId().startsWith("file/")) names.add(0, pack.getTitle().getString());
        }
        return names;
    }

    @Override
    public int entities() {
        return minecraft.level.getEntityCount();
    }
}
