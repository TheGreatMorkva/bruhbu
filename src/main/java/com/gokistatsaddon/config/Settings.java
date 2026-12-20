package com.gokistatsaddon.config;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.logging.Logger;

/**
 * Entry point of the GokiStats extended configuration.
 *
 * <pre>
 *   Settings.load(event.getModConfigurationDirectory());      // once, in preInit
 *   float mod = Settings.ability(Abilities.SWIMMING).modifier();
 *   int dist  = Settings.ability(Abilities.FURNACE_FINESSE).getInt("distance");
 * </pre>
 *
 * The file config/gokistats_extended.cfg has one [section] per ability that contains only that
 * ability's parameters. Missing or invalid values fall back to defaults, out-of-range
 * numbers are clamped, and the file is rewritten in normalized form on load.
 */
public final class Settings {
    public static final String FILE_NAME = "gokistats_extended.cfg";

    private static final Logger LOG = Logger.getLogger("GokiStatsConfigAddon");
    private static final Map<String, Section> SECTIONS = Abilities.create();
    private static File file;

    private Settings() {}

    /** Loads (or creates) config/gokistats_extended.cfg inside the given config directory. */
    public static synchronized void load(File configDir) {
        file = new File(configDir, FILE_NAME);
        reload();
    }

    /** Re-reads the file. Can be called at any time after load(). */
    public static synchronized void reload() {
        if (file == null) throw new IllegalStateException("Settings.load(configDir) has not been called yet");
        String text = null;
        if (file.isFile()) {
            try {
                text = new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8);
            } catch (IOException e) {
                LOG.warning("Cannot read " + file + ": " + e);
            }
        }
        List<String> warnings = new ArrayList<String>();
        Map<String, Map<String, Object>> fresh = new LinkedHashMap<String, Map<String, Object>>();
        for (Section s : SECTIONS.values()) {
            Map<String, Object> d = new LinkedHashMap<String, Object>();
            for (Param p : s.params()) d.put(p.name, p.defaultValue);
            fresh.put(s.id(), d);
        }
        if (text != null) parse(text, fresh, warnings);
        for (String w : warnings) LOG.warning(FILE_NAME + ": " + w);
        for (Section s : SECTIONS.values()) s.replace(fresh.get(s.id()));

        String out = render();
        if (!out.equals(text)) write(out);
    }

    /** Writes the current values to disk (use after Section.set). */
    public static synchronized void save() {
        if (file == null) throw new IllegalStateException("Settings.load(configDir) has not been called yet");
        write(render());
    }

    public static Section general() { return SECTIONS.get(Abilities.GENERAL); }

    /** Returns the section of one ability, e.g. Settings.ability(Abilities.SWIMMING). */
    public static Section ability(String id) {
        Section s = SECTIONS.get(id);
        if (s == null || Abilities.GENERAL.equals(id)) throw new IllegalArgumentException("Unknown ability '" + id + "'");
        return s;
    }

    /** All abilities (without the general section) in file order. */
    public static Collection<Section> abilities() {
        List<Section> out = new ArrayList<Section>(SECTIONS.values());
        out.remove(general());
        return out;
    }

    // ------------------------------------------------------------------ parsing

    private static void parse(String text, Map<String, Map<String, Object>> fresh, List<String> warnings) {
        Section cur = null;
        boolean inUnknown = false;
        String[] lines = text.split("\r?\n", -1);
        for (int i = 0; i < lines.length; i++) {
            String line = lines[i].trim();
            if (i == 0 && line.startsWith("\uFEFF")) line = line.substring(1).trim();
            if (line.isEmpty() || line.startsWith("#") || line.startsWith(";")) continue;
            int no = i + 1;
            if (line.startsWith("[") && line.endsWith("]")) {
                String name = line.substring(1, line.length() - 1).trim();
                cur = SECTIONS.get(name);
                inUnknown = cur == null;
                if (inUnknown) warnings.add("line " + no + ": unknown section [" + name + "] ignored");
                continue;
            }
            int eq = line.indexOf('=');
            if (eq < 0) {
                warnings.add("line " + no + ": expected 'key = value'");
                continue;
            }
            if (cur == null) {
                if (!inUnknown) warnings.add("line " + no + ": value outside of a [section] ignored");
                continue;
            }
            String key = line.substring(0, eq).trim();
            Param p = cur.param(key);
            if (p == null) {
                warnings.add("line " + no + ": [" + cur.id() + "] has no parameter '" + key + "' (ignored)");
                continue;
            }
            Object v;
            String rawValue = line.substring(eq + 1).trim();
            try {
                v = p.parse(rawValue);
            } catch (IllegalArgumentException e) {
                warnings.add("line " + no + ": [" + cur.id() + "] " + key + " = '" + rawValue + "': " + e.getMessage()
                        + " - using default " + p.format(p.defaultValue));
                continue;
            }
            Object c = p.clamp(v);
            if (!c.equals(v)) {
                warnings.add("line " + no + ": [" + cur.id() + "] " + key + ": " + p.format(v)
                        + " is out of range (" + p.rangeText() + "), using " + p.format(c));
            }
            fresh.get(cur.id()).put(key, c);
        }
    }

    // ------------------------------------------------------------------ writing

    private static String render() {
        StringBuilder sb = new StringBuilder();
        sb.append("# GokiStats extended configuration\n");
        sb.append("# Every ability has its own [section] with only the parameters it uses.\n");
        sb.append("# Missing or invalid values fall back to the defaults; this file is rewritten when the game loads it.\n");
        sb.append("# Lists are written as [\"a\", \"b\"].\n");
        for (Section s : SECTIONS.values()) {
            sb.append('\n').append('[').append(s.id()).append("]\n");
            sb.append("# ").append(s.comment()).append('\n');
            for (Param p : s.params()) {
                sb.append("# ").append(p.comment).append('\n');
                String range = p.rangeText();
                sb.append("# default: ").append(p.format(p.defaultValue));
                if (range != null) sb.append(", ").append(range);
                sb.append('\n');
                sb.append(p.name).append(" = ").append(p.format(s.raw(p.name))).append('\n');
            }
        }
        return sb.toString();
    }

    private static void write(String content) {
        try {
            File dir = file.getParentFile();
            if (dir != null) Files.createDirectories(dir.toPath());
            File tmp = new File(file.getPath() + ".tmp");
            Files.write(tmp.toPath(), content.getBytes(StandardCharsets.UTF_8));
            Files.move(tmp.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            LOG.warning("Cannot write " + file + ": " + e);
        }
    }
}
