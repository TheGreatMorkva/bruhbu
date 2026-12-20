package com.gokistatsaddon;

import com.gokistatsaddon.config.Abilities;
import com.gokistatsaddon.config.Section;
import com.gokistatsaddon.config.Settings;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.tileentity.TileEntityFurnace;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.DamageSource;
import net.minecraft.world.WorldServer;
import net.minecraft.world.storage.loot.LootContext;
import net.minecraft.world.storage.loot.LootTable;
import net.minecraftforge.event.world.BlockEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.event.FMLPreInitializationEvent;
import net.minecraftforge.fml.common.event.FMLLoadCompleteEvent;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.common.MinecraftForge;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.Random;

/** MTweaker configuration and behavior extension for GokiStats 1.2.9. */
@Mod(modid = GokiStatsConfigAddon.MODID, name = "MTweaker (GokiStats Addon)", version = "1.2.0",
     dependencies = "required-after:gokistats@[1.2.9,)")
public final class GokiStatsConfigAddon {
    public static final String MODID = "mtweaker_gokistats";
    private static final Logger LOG = LogManager.getLogger(MODID);

    @Mod.EventHandler
    public void preInit(FMLPreInitializationEvent event) {
        Settings.load(event.getModConfigurationDirectory());
        try {
            applyGlobal(); // before GokiStats' client init/key registration and gameplay handlers
        } catch (Throwable t) {
            LOG.error("Failed to apply MTweaker global settings", t);
        }
        MinecraftForge.EVENT_BUS.register(this);
        LOG.info("Loaded MTweaker extended configuration for GokiStats.");
    }

    @Mod.EventHandler
    public void loadComplete(FMLLoadCompleteEvent event) {
        applyAllStats();
        applyLootTables();
        LOG.info("MTweaker compatibility layer initialized.");
    }

    private static void applyGlobal() throws Exception {
        Class<?> cfg = Class.forName("net.infstudio.goki.common.config.GokiConfig");
        Section g = Settings.general();
        setStatic(cfg, "keyBindingEnabled", Boolean.valueOf(g.getBool("keyBindingEnabled")));
        setStatic(cfg, "initiativeSync", Boolean.valueOf(g.getBool("initiativeSync")));
        setStatic(cfg, "syncTicks", Integer.valueOf(g.getInt("syncTicks")));
        Object modifiers = cfg.getField("globalModifiers").get(null);
        set(modifiers, "globalCostMultiplier", Float.valueOf(g.getFloat("costMultiplier")));
        set(modifiers, "globalLimitMultiplier", Float.valueOf(g.getFloat("limitMultiplier")));
        set(modifiers, "globalBonusMultiplier", Float.valueOf(g.getFloat("bonusMultiplier")));
        set(modifiers, "loseStatsOnDeath", Boolean.valueOf(g.getBool("loseStatsOnDeath")));
        set(modifiers, "loseStatsMultiplier", Float.valueOf(g.getFloat("loseStatsMultiplier")));
        set(modifiers, "globalMaxRevertLevel", Integer.valueOf(g.getInt("maxRevertLevel")));
        set(modifiers, "globalRevertFactor", Float.valueOf(g.getFloat("revertFactor")));
        Object support = cfg.getField("support").get(null);
        set(support, "reaperLimit", Float.valueOf(Settings.ability(Abilities.REAPER).getFloat("healthLimit")));
    }

    @SuppressWarnings("unchecked")
    private static void applyAllStats() {
        try {
            Class<?> base = Class.forName("net.infstudio.goki.api.stat.StatBase");
            Iterable<Object> all = (Iterable<Object>) base.getField("stats").get(null);
            int applied = 0;
            for (Object stat : all) {
                try {
                    String key = String.valueOf(stat.getClass().getMethod("getKey").invoke(stat));
                    String id = normalizeKey(key);
                    if (id == null) continue;
                    Section section;
                    try { section = Settings.ability(id); }
                    catch (IllegalArgumentException ignored) { continue; }
                    setIfPresent(stat, "bonusMultiplier", Float.valueOf(section.getFloat("modifier")));
                    if (section.has("tools")) applyToolList(stat, section.getList("tools"));
                    if (section.has("damageSources")) setIfPresent(stat, "damageSources", new ArrayList<String>(section.getList("damageSources")));
                    // save() copies live fields into GokiStats' own Configurable object and persists it.
                    try { stat.getClass().getMethod("save").invoke(stat); }
                    catch (NoSuchMethodException ignored) { }
                    applied++;
                } catch (Throwable perStat) {
                    LOG.error("Could not apply MTweaker settings to stat " + stat, perStat);
                }
            }
            LOG.info("Applied MTweaker settings to " + applied + " GokiStats stat entries.");
        } catch (Throwable t) {
            LOG.error("Could not enumerate GokiStats stats", t);
        }
    }

    private static void applyLootTables() {
        try {
            Class<?> cfg = Class.forName("net.infstudio.goki.common.config.GokiConfig");
            String[] treasure = Settings.ability(Abilities.TREASURE_FINDER).getList("lootTables").toArray(new String[0]);
            String[] magician = Settings.ability(Abilities.MINING_MAGICIAN).getList("lootTables").toArray(new String[0]);
            setStatic(cfg, "treasureFinderLootTables", treasure);
            setStatic(cfg, "miningMagicianLootTables", magician);

            // GokiStats snapshots these arrays in LootConfigDeserializer's static initializer.
            Class<?> deserializer = Class.forName("net.infstudio.goki.common.loot.LootConfigDeserializer");
            replaceDeserializerConfig(deserializer.getField("TREASURE_FINDER").get(null), treasure);
            replaceDeserializerConfig(deserializer.getField("MINING_MAGICIAN").get(null), magician);
            deserializer.getMethod("reloadAll").invoke(null);

            // Its fixed reward-pool predicate is disabled by the coremod hook; the addon handler
            // below is the sole Mining Magician reward path when this config is installed.
        } catch (Throwable t) {
            LOG.error("Could not install MTweaker loot-table configuration", t);
        }
    }

    private static void replaceDeserializerConfig(Object instance, String[] values) throws Exception {
        Field config = instance.getClass().getField("configValue");
        config.set(instance, new ArrayList<String>(Arrays.asList(values)));
        Field functions = instance.getClass().getField("lootFunctions");
        functions.set(instance, new ArrayList<Object>());
    }

    private static String normalizeKey(String key) {
        String k = key;
        if (k.startsWith("grpg_")) k = k.substring(5);
        int colon = k.indexOf(':');
        if (colon >= 0) k = k.substring(colon + 1);
        if (k.equalsIgnoreCase("stat_feather_fall") || k.equalsIgnoreCase("featherFall")) return Abilities.FEATHER_FALL;
        if (k.equalsIgnoreCase("furnace_finesse")) return Abilities.FURNACE_FINESSE;
        if (k.equalsIgnoreCase("treasure_finder")) return Abilities.TREASURE_FINDER;
        if (k.equalsIgnoreCase("mining_magician")) return Abilities.MINING_MAGICIAN;
        if (k.equalsIgnoreCase("health")) return Abilities.MAX_HEALTH;
        StringBuilder out = new StringBuilder(); boolean upper = false;
        for (char c : k.toCharArray()) {
            if (c == '_' || c == '-') { upper = true; continue; }
            out.append(upper ? Character.toUpperCase(c) : c); upper = false;
        }
        if (out.length() == 0) return null;
        out.setCharAt(0, Character.toLowerCase(out.charAt(0)));
        return out.toString();
    }

    private static void applyToolList(Object stat, List<String> entries) throws Exception {
        Field supports;
        try { supports = stat.getClass().getField("supports"); }
        catch (NoSuchFieldException e) { return; }
        Class<?> tuple = Class.forName("net.infstudio.goki.common.stat.tool.ItemIdMetadataTuple");
        java.lang.reflect.Constructor<?> ctor = tuple.getConstructor(String.class, Integer.TYPE);
        List<Object> converted = new ArrayList<Object>();
        for (String raw : entries) {
            String entry = raw.trim();
            int meta = 0;
            int at = entry.lastIndexOf('@');
            if (at >= 0) {
                meta = Integer.parseInt(entry.substring(at + 1).trim());
                entry = entry.substring(0, at).trim();
            }
            if (entry.length() == 0) continue;
            converted.add(ctor.newInstance(entry, Integer.valueOf(meta)));
        }
        supports.set(stat, converted);
    }

    private static void setStatic(Class<?> owner, String name, Object value) throws Exception {
        Field f = owner.getField(name); f.set(null, value);
    }
    private static void set(Object target, String name, Object value) throws Exception {
        Field f = target.getClass().getField(name); f.set(target, value);
    }
    private static void setIfPresent(Object target, String name, Object value) throws Exception {
        try { set(target, name, value); } catch (NoSuchFieldException ignored) { }
    }

    /** Custom Mining Magician table support, replacing GokiStats' fixed reward pools. */
    @SubscribeEvent(priority = EventPriority.LOW, receiveCanceled = false)
    public void miningMagicianLoot(BlockEvent.HarvestDropsEvent event) {
        EntityPlayer player = event.getHarvester();
        if (player == null || player.world.isRemote || !(player.world instanceof WorldServer)) return;
        try {
            Class<?> deserializer = Class.forName("net.infstudio.goki.common.loot.LootConfigDeserializer");
            Object mapper = deserializer.getField("MINING_MAGICIAN").get(null);
            Optional<?> location = (Optional<?>) deserializer.getMethod("getLocationForBlock", net.minecraft.block.state.IBlockState.class).invoke(mapper, event.getState());
            if (!location.isPresent()) return;
            Class<?> stats = Class.forName("net.infstudio.goki.api.stat.Stats");
            Object stat = stats.getField("MINING_MAGICIAN").get(null);
            float chance = ((Number) stat.getClass().getMethod("getBonus", EntityPlayer.class).invoke(stat, player)).floatValue();
            if (chance <= 0.0F) return;
            Random random = player.getRNG();
            int originalDrops = event.getDrops().size();
            if (originalDrops == 0) return;
            WorldServer world = (WorldServer) player.world;
            ResourceLocation tableId = (ResourceLocation) location.get();
            LootTable table = world.getLootTableManager().getLootTableFromLocation(tableId);
            for (int i = 0; i < originalDrops; i++) {
                if (random.nextFloat() * 100.0F > chance) continue;
                LootContext context = new LootContext(player.getLuck(), world, world.getLootTableManager(), player, player, DamageSource.GENERIC);
                event.getDrops().addAll(table.generateLootForPools(random, context));
            }
        } catch (Throwable t) {
            LOG.error("Mining Magician loot-table roll failed", t);
        }
    }
}
