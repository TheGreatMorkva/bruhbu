package com.gokistatsaddon.config;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Declares every ability and exactly the parameters it has.
 * To give an ability a new setting, add a Param to its section below.
 */
public final class Abilities {
    public static final String GENERAL = "general";

    public static final String MINING = "mining";
    public static final String DIGGING = "digging";
    public static final String CHOPPING = "chopping";
    public static final String TRIMMING = "trimming";
    public static final String PROTECTION = "protection";
    public static final String TEMPERING = "tempering";
    public static final String TOUGH_SKIN = "toughSkin";
    public static final String FEATHER_FALL = "featherFall";
    public static final String LEAPER_H = "leaperH";
    public static final String LEAPER_V = "leaperV";
    public static final String SWIMMING = "swimming";
    public static final String CLIMBING = "climbing";
    public static final String PUGILISM = "pugilism";
    public static final String SWORDSMANSHIP = "swordsmanship";
    public static final String BOWMANSHIP = "bowmanship";
    public static final String REAPER = "reaper";
    public static final String FURNACE_FINESSE = "furnaceFinesse";
    public static final String TREASURE_FINDER = "treasureFinder";
    public static final String STEALTH = "stealth";
    public static final String STEADY_GUARD = "steadyGuard";
    public static final String MINING_MAGICIAN = "miningMagician";
    public static final String MAX_HEALTH = "maxHealth";
    public static final String ROLL = "roll";

    private Abilities() {}

    private static Param modifier(String what) {
        return Param.floating("modifier", 1.0, 0.0, 1000.0,
                "Multiplier of " + what + ". 1.0 = original strength, 0 = no bonus.");
    }

    private static Param tools(String what, String... defaults) {
        return Param.list("tools", "Items that " + what + ". Format: modid:item or modid:item@meta.", defaults);
    }

    private static Param damageSources(String what, String... defaults) {
        return Param.list("damageSources", "Damage source names that " + what + " (DamageSource.damageType).", defaults);
    }

    /** Builds a fresh set of sections (with default values) in file order. */
    static Map<String, Section> create() {
        Map<String, Section> m = new LinkedHashMap<String, Section>();
        add(m, new Section(GENERAL, "Settings shared by the whole mod.",
                Param.bool("keyBindingEnabled", true,
                        "Register the key binding that opens the stats screen. If false it can only be opened by command."),
                Param.bool("initiativeSync", false, "Periodically synchronize all stat data to the client."),
                Param.integer("syncTicks", 400, 20, Integer.MAX_VALUE, "Ticks between synchronizations (400 = 20 s)."),
                Param.floating("costMultiplier", 1.0, 0.0, 1000.0, "Multiplier of the cost to upgrade every ability."),
                Param.floating("limitMultiplier", 2.5, 0.0, 1000.0,
                        "Multiplier of the maximum level of every ability. 0 = use the built-in maximum."),
                Param.floating("bonusMultiplier", 1.0, 0.0, 1000.0,
                        "Multiplier of the bonus of every ability, applied on top of each ability's own modifier."),
                Param.bool("loseStatsOnDeath", false, "Lose ability levels on death."),
                Param.floating("loseStatsMultiplier", 1.0, 0.0, 1.0, "Share of levels lost on death."),
                Param.integer("maxRevertLevel", -1, -1, Integer.MAX_VALUE,
                        "Maximum number of levels of one ability that can be reverted. -1 = no limit, 0 = reverting disabled."),
                Param.floating("revertFactor", 0.8, 0.0, 1.0, "Share of the spent experience returned when a level is reverted.")));

        add(m, new Section(MINING, "Mining Proficiency: mine faster with pickaxes.",
                modifier("the mining speed bonus"),
                tools("get the bonus", "minecraft:wooden_pickaxe", "minecraft:stone_pickaxe", "minecraft:iron_pickaxe",
                        "minecraft:golden_pickaxe", "minecraft:diamond_pickaxe")));
        add(m, new Section(DIGGING, "Digging Proficiency: dig faster with shovels.",
                modifier("the digging speed bonus"),
                tools("get the bonus", "minecraft:wooden_shovel", "minecraft:stone_shovel", "minecraft:iron_shovel",
                        "minecraft:golden_shovel", "minecraft:diamond_shovel")));
        add(m, new Section(CHOPPING, "Chopping Proficiency: chop faster with axes.",
                modifier("the chopping speed bonus"),
                tools("get the bonus", "minecraft:wooden_axe", "minecraft:stone_axe", "minecraft:iron_axe",
                        "minecraft:golden_axe", "minecraft:diamond_axe")));
        add(m, new Section(TRIMMING, "Trimming Proficiency: trim faster with shears.",
                modifier("the trimming speed bonus"),
                tools("get the bonus", "minecraft:shears")));

        add(m, new Section(PROTECTION, "Protection: take less damage from most enemy attacks.",
                modifier("the damage reduction"),
                damageSources("are reduced", "mob")));
        add(m, new Section(TEMPERING, "Tempering: take less damage from fire and lava.",
                modifier("the damage reduction"),
                damageSources("are reduced", "lava", "inFire", "onFire")));
        add(m, new Section(TOUGH_SKIN, "Tough Skin: take less damage from explosions.",
                modifier("the damage reduction"),
                damageSources("are reduced", "explosion", "explosion.player")));
        add(m, new Section(FEATHER_FALL, "Feather Fall: take less damage from long falls.",
                modifier("the fall damage reduction"),
                damageSources("are reduced", "fall"),
                Param.floating("heightPerLevel", 0.1, 0.0, 10.0, "Extra safe fall height, in blocks, gained per level.")));

        add(m, new Section(LEAPER_H, "Leaper (horizontal): jump farther when sprinting.",
                modifier("the horizontal jump bonus")));
        add(m, new Section(LEAPER_V, "Leaper (vertical): jump higher when sprinting.",
                modifier("the vertical jump bonus")));
        add(m, new Section(SWIMMING, "Swimming: swim faster.",
                modifier("the swimming speed bonus")));
        add(m, new Section(CLIMBING, "Climbing: climb faster.",
                modifier("the climbing speed bonus")));

        add(m, new Section(PUGILISM, "Pugilism: deal more damage bare-handed.",
                modifier("the bonus damage")));
        add(m, new Section(SWORDSMANSHIP, "Swordsmanship: deal more damage with swords.",
                modifier("the bonus damage"),
                tools("get the bonus", "minecraft:wooden_sword", "minecraft:stone_sword", "minecraft:iron_sword",
                        "minecraft:golden_sword", "minecraft:diamond_sword")));
        add(m, new Section(BOWMANSHIP, "Bowmanship: deal more damage with bows.",
                modifier("the bonus damage"),
                tools("get the bonus", "minecraft:bow")));
        add(m, new Section(REAPER, "Reaper: chance to instantly kill weak enemies.",
                modifier("the instant-kill chance"),
                Param.floating("healthLimit", 20.0, 1.0, 1024.0,
                        "Only enemies whose max health is at or below this value can be reaped.")));

        add(m, new Section(FURNACE_FINESSE, "Furnace Finesse: smelt faster near furnaces.",
                modifier("the smelting speed-up"),
                Param.list("blocks", "Blocks that are sped up. Format: modid:block or modid:block@meta.",
                        "minecraft:furnace", "minecraft:lit_furnace"),
                Param.integer("distance", 8, 1, 64,
                        "Radius in blocks around the player within which the listed blocks are sped up.")));
        add(m, new Section(TREASURE_FINDER, "Treasure Finder: find extra items when harvesting blocks.",
                modifier("the chance to find extra items"),
                Param.list("lootTables",
                        "Pairs block|loot_table. The block is modid:block or ore:<oreDictName>.",
                        "ore:dirt|gokistats:treasure_finder/dirt",
                        "ore:treeLeaves|gokistats:treasure_finder/leaves",
                        "minecraft:tallgrass|gokistats:treasure_finder/grass")));
        add(m, new Section(MINING_MAGICIAN, "Mining Magician: find extra materials when mining ores.",
                modifier("the chance to find extra materials"),
                Param.list("lootTables",
                        "Pairs block|loot_table. The block is modid:block or ore:<oreDictName>.",
                        "ore:oreIron|gokistats:mining_magician/ore",
                        "ore:oreCoal|gokistats:mining_magician/ore",
                        "ore:oreRedstone|gokistats:mining_magician/ore",
                        "ore:oreDiamond|gokistats:mining_magician/ore",
                        "ore:oreGold|gokistats:mining_magician/ore",
                        "ore:oreEmerald|gokistats:mining_magician/ore")));

        add(m, new Section(STEALTH, "Stealth: move faster and reap more often while sneaking.",
                modifier("the sneaking speed bonus"),
                Param.floating("reaperModifier", 1.0, 0.0, 1000.0,
                        "Multiplier of the extra Reaper chance while sneaking.")));
        add(m, new Section(STEADY_GUARD, "Steady Guard: less knockback while blocking.",
                modifier("the knockback reduction")));
        add(m, new Section(MAX_HEALTH, "Health: gain extra max health.",
                modifier("the extra max health per level")));
        add(m, new Section(ROLL, "Roll: chance to avoid damage and counterattack.",
                modifier("the chance to roll")));
        return Collections.unmodifiableMap(m);
    }

    private static void add(Map<String, Section> m, Section s) {
        m.put(s.id(), s);
    }
}
