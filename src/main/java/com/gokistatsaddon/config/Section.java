package com.gokistatsaddon.config;

import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * One section of the config: either "general" or a single ability.
 * A section only knows the parameters that were declared for it.
 */
public final class Section {
    private final String id;
    private final String comment;
    private final Map<String, Param> params = new LinkedHashMap<String, Param>();
    private volatile Map<String, Object> values;

    Section(String id, String comment, Param... declared) {
        this.id = id;
        this.comment = comment;
        for (Param p : declared) params.put(p.name, p);
        reset();
    }

    public String id() { return id; }

    public String comment() { return comment; }

    public Collection<Param> params() { return Collections.unmodifiableCollection(params.values()); }

    public Collection<String> keys() { return Collections.unmodifiableSet(params.keySet()); }

    public boolean has(String key) { return params.containsKey(key); }

    Param param(String key) { return params.get(key); }

    private Object get(String key, Param.Type type) {
        Param p = params.get(key);
        if (p == null) throw new IllegalArgumentException("[" + id + "] has no parameter '" + key + "'");
        if (p.type != type) throw new IllegalArgumentException("[" + id + "] '" + key + "' is " + p.type + ", not " + type);
        return values.get(key);
    }

    public float getFloat(String key) { return ((Float) get(key, Param.Type.FLOAT)).floatValue(); }

    public int getInt(String key) { return ((Integer) get(key, Param.Type.INT)).intValue(); }

    public boolean getBool(String key) { return ((Boolean) get(key, Param.Type.BOOL)).booleanValue(); }

    @SuppressWarnings("unchecked")
    public List<String> getList(String key) { return (List<String>) get(key, Param.Type.LIST); }

    /** Shortcut for getFloat("modifier"): the multiplier of the bonus this ability gives. */
    public float modifier() { return getFloat("modifier"); }

    /** Changes a value at runtime (type-checked, range applied). Call Settings.save() to persist it. */
    public synchronized void set(String key, Object value) {
        Param p = params.get(key);
        if (p == null) throw new IllegalArgumentException("[" + id + "] has no parameter '" + key + "'");
        Map<String, Object> copy = new LinkedHashMap<String, Object>(values);
        copy.put(key, p.coerce(value));
        values = Collections.unmodifiableMap(copy);
    }

    synchronized void replace(Map<String, Object> fresh) {
        values = Collections.unmodifiableMap(new LinkedHashMap<String, Object>(fresh));
    }

    synchronized void reset() {
        Map<String, Object> d = new LinkedHashMap<String, Object>();
        for (Param p : params.values()) d.put(p.name, p.defaultValue);
        values = Collections.unmodifiableMap(d);
    }

    Object raw(String key) { return values.get(key); }
}
