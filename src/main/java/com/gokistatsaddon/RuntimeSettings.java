package com.gokistatsaddon;

import com.gokistatsaddon.config.Abilities;
import com.gokistatsaddon.config.Settings;
import net.minecraft.block.state.IBlockState;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.tileentity.TileEntityFurnace;
import net.minecraft.util.ITickable;
import net.infstudio.goki.api.stat.Stats;
import net.minecraft.entity.player.EntityPlayer;
import it.unimi.dsi.fastutil.ints.IntList;
import net.minecraft.util.ResourceLocation;

/** Runtime values called by the narrow GokiStats bytecode hooks. */
public final class RuntimeSettings {
    private RuntimeSettings() { }

    public static double featherFallHeightPerLevel() {
        try { return Settings.ability(Abilities.FEATHER_FALL).getFloat("heightPerLevel"); }
        catch (Throwable ignored) { return 0.1D; }
    }
    public static float featherFallHeightPerLevelFloat() { return (float) featherFallHeightPerLevel(); }
    public static void handleFurnace(EntityPlayer player) {
        if (player == null || player.world == null || player.world.isRemote) return;
        float bonus;
        try { bonus = Stats.FURNACE_FINESSE.getBonus(player); }
        catch (Throwable ignored) { return; }
        if (bonus <= 0.0F) return;
        double radius = furnaceDistance();
        double radiusSq = radius * radius;
        java.util.List<?> loaded = new java.util.ArrayList<Object>(player.world.loadedTileEntityList);
        for (Object object : loaded) {
            if (!(object instanceof TileEntity)) continue;
            TileEntity tile = (TileEntity) object;
            if (!(tile instanceof ITickable) || tile.isInvalid() || tile.getWorld() != player.world) continue;
            if (tile.getPos() == null || player.getDistanceSq(tile.getPos()) >= radiusSq) continue;
            if (!isAllowedFurnace(player, tile)) continue;
            if (tile instanceof TileEntityFurnace && !((TileEntityFurnace) tile).isBurning()) continue;
            for (int i = 0; i < bonus; i++) ((ITickable) tile).update();
        }
    }

    public static double furnaceDistance() {
        try { return Settings.ability(Abilities.FURNACE_FINESSE).getInt("distance"); }
        catch (Throwable ignored) { return 4.0D; }
    }
    public static void scaleTreasureChances(IntList chances) {
        if (chances == null) return;
        float multiplier;
        try { multiplier = Settings.ability(Abilities.TREASURE_FINDER).getFloat("modifier"); }
        catch (Throwable ignored) { multiplier = 1.0F; }
        for (int i = 0; i < chances.size(); i++) {
            int scaled = Math.round(chances.getInt(i) * multiplier);
            chances.set(i, Math.max(0, Math.min(10000, scaled)));
        }
    }

    public static float scaleStealthReaper(float base) {
        try { return base * Settings.ability(Abilities.STEALTH).getFloat("reaperModifier"); }
        catch (Throwable ignored) { return base; }
    }
    public static boolean isAllowedFurnace(EntityPlayer player, TileEntity tile) {
        if (!(tile instanceof TileEntityFurnace)) return false;
        if (tile.getWorld() == null || tile.getPos() == null) return false;
        IBlockState state = tile.getWorld().getBlockState(tile.getPos());
        ResourceLocation name = state.getBlock().getRegistryName();
        if (name == null) return false;
        int meta = state.getBlock().getMetaFromState(state);
        for (String raw : Settings.ability(Abilities.FURNACE_FINESSE).getList("blocks")) {
            String entry = raw.trim();
            int requiredMeta = -1;
            int at = entry.lastIndexOf('@');
            if (at >= 0) {
                try { requiredMeta = Integer.parseInt(entry.substring(at + 1).trim()); }
                catch (NumberFormatException ignored) { continue; }
                entry = entry.substring(0, at).trim();
            }
            if (entry.equals(name.toString()) && (requiredMeta < 0 || requiredMeta == meta)) return true;
        }
        return false;
    }
}
