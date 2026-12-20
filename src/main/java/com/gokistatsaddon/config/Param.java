package com.gokistatsaddon.config;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/** Description of one configurable parameter: name, type, default value, allowed range and comment. */
public final class Param {
    public enum Type { FLOAT, INT, BOOL, LIST }

    public final String name;
    public final Type type;
    public final Object defaultValue;
    public final double min;
    public final double max;
    public final String comment;

    private Param(String name, Type type, Object def, double min, double max, String comment) {
        this.name = name;
        this.type = type;
        this.defaultValue = def;
        this.min = min;
        this.max = max;
        this.comment = comment;
    }

    public static Param floating(String name, double def, double min, double max, String comment) {
        return new Param(name, Type.FLOAT, Float.valueOf((float) def), min, max, comment);
    }

    public static Param integer(String name, int def, int min, int max, String comment) {
        return new Param(name, Type.INT, Integer.valueOf(def), min, max, comment);
    }

    public static Param bool(String name, boolean def, String comment) {
        return new Param(name, Type.BOOL, Boolean.valueOf(def), 0, 0, comment);
    }

    public static Param list(String name, String comment, String... def) {
        List<String> copy = Collections.unmodifiableList(new ArrayList<String>(Arrays.asList(def)));
        return new Param(name, Type.LIST, copy, 0, 0, comment);
    }

    /** Parses the text after '=' into a typed value (range is not applied). */
    Object parse(String raw) {
        String s = raw.trim();
        try {
            switch (type) {
                case FLOAT: {
                    if (s.endsWith("f") || s.endsWith("F")) s = s.substring(0, s.length() - 1);
                    float f = Float.parseFloat(s);
                    if (Float.isNaN(f) || Float.isInfinite(f)) throw new IllegalArgumentException("not a finite number");
                    return Float.valueOf(f);
                }
                case INT:
                    return Integer.valueOf(new BigDecimal(s).intValueExact());
                case BOOL:
                    if (s.equalsIgnoreCase("true")) return Boolean.TRUE;
                    if (s.equalsIgnoreCase("false")) return Boolean.FALSE;
                    throw new IllegalArgumentException("expected true or false");
                default:
                    return parseList(s);
            }
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("expected a " + (type == Type.INT ? "whole number" : "number"));
        } catch (ArithmeticException e) {
            throw new IllegalArgumentException("expected a whole number");
        }
    }

    private static List<String> parseList(String s) {
        if (s.startsWith("[")) {
            if (!s.endsWith("]")) throw new IllegalArgumentException("missing closing ']'");
            s = s.substring(1, s.length() - 1);
        }
        List<String> out = new ArrayList<String>();
        StringBuilder cur = new StringBuilder();
        boolean quoted = false;
        for (int i = 0; i < s.length(); i++) {
            char ch = s.charAt(i);
            if (ch == '"') {
                quoted = !quoted;
            } else if (ch == ',' && !quoted) {
                flush(cur, out);
            } else {
                cur.append(ch);
            }
        }
        if (quoted) throw new IllegalArgumentException("unterminated quote");
        flush(cur, out);
        return Collections.unmodifiableList(out);
    }

    private static void flush(StringBuilder cur, List<String> out) {
        String t = cur.toString().trim();
        if (!t.isEmpty()) out.add(t);
        cur.setLength(0);
    }

    /** Checks the type of a programmatically supplied value and applies the range. */
    @SuppressWarnings("unchecked")
    Object coerce(Object v) {
        switch (type) {
            case FLOAT:
                if (!(v instanceof Number)) throw new IllegalArgumentException(name + " expects a number");
                return clamp(Float.valueOf(((Number) v).floatValue()));
            case INT:
                if (!(v instanceof Number)) throw new IllegalArgumentException(name + " expects a number");
                return clamp(Integer.valueOf(((Number) v).intValue()));
            case BOOL:
                if (!(v instanceof Boolean)) throw new IllegalArgumentException(name + " expects a boolean");
                return v;
            default:
                if (!(v instanceof List)) throw new IllegalArgumentException(name + " expects a list of strings");
                List<String> copy = new ArrayList<String>();
                for (Object o : (List<Object>) v) copy.add(String.valueOf(o));
                return Collections.unmodifiableList(copy);
        }
    }

    Object clamp(Object v) {
        if (type == Type.FLOAT) {
            float f = ((Float) v).floatValue();
            return Float.valueOf((float) Math.max(min, Math.min(max, f)));
        }
        if (type == Type.INT) {
            int i = ((Integer) v).intValue();
            return Integer.valueOf((int) Math.max(min, Math.min(max, i)));
        }
        return v;
    }

    @SuppressWarnings("unchecked")
    String format(Object v) {
        if (type == Type.LIST) {
            StringBuilder sb = new StringBuilder("[");
            boolean first = true;
            for (String s : (List<String>) v) {
                if (!first) sb.append(", ");
                sb.append('"').append(s).append('"');
                first = false;
            }
            return sb.append(']').toString();
        }
        return String.valueOf(v);
    }

    String rangeText() {
        if (type == Type.FLOAT) return "range: " + (float) min + " ~ " + (float) max;
        if (type == Type.INT) {
            return max >= Integer.MAX_VALUE ? "min: " + (int) min : "range: " + (int) min + " ~ " + (int) max;
        }
        return null;
    }
}
