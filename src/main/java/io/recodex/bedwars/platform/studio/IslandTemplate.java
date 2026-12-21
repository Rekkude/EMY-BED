package io.recodex.bedwars.platform.studio;

import java.util.*;

/**
 * Reusable island template with relative block palette, team markers,
 * and immutable transform operations (rotate, mirror, duplicate/place).
 */
public final class IslandTemplate {
    public static final int MAX_BLOCKS = 4096;

    private final String id;
    private final String biomeTag;
    private final Map<Vec3i, String> blocks;
    private final Vec3i spawn;
    private final Vec3i anchor;
    private final Vec3i generator;
    private final Vec3i alternateSocket;
    private final Vec3i shop;

    public IslandTemplate(
            String id,
            String biomeTag,
            Map<Vec3i, String> blocks,
            Vec3i spawn,
            Vec3i anchor,
            Vec3i generator,
            Vec3i alternateSocket,
            Vec3i shop) {
        if (id == null || !id.matches("[a-z0-9][a-z0-9_-]{0,31}")) {
            throw new IllegalArgumentException("Template ID invalido: " + id);
        }
        if (blocks == null || blocks.size() > MAX_BLOCKS) {
            throw new IllegalArgumentException("Cantidad de bloques invalida (max " + MAX_BLOCKS + ")");
        }
        this.id = id;
        this.biomeTag = biomeTag == null || biomeTag.trim().isEmpty() ? "default" : biomeTag.trim();
        this.blocks = Collections.unmodifiableMap(new LinkedHashMap<>(blocks));
        this.spawn = spawn;
        this.anchor = anchor;
        this.generator = generator;
        this.alternateSocket = alternateSocket;
        this.shop = shop;
    }

    public String id() { return id; }
    public String biomeTag() { return biomeTag; }
    public Map<Vec3i, String> blocks() { return blocks; }
    public Vec3i spawn() { return spawn; }
    public Vec3i anchor() { return anchor; }
    public Vec3i generator() { return generator; }
    public Vec3i alternateSocket() { return alternateSocket; }
    public Vec3i shop() { return shop; }

    public IslandTemplate rotateY(int quarterTurns) {
        int q = ((quarterTurns % 4) + 4) % 4;
        if (q == 0) return this;
        Map<Vec3i, String> rotated = new LinkedHashMap<>(blocks.size());
        for (Map.Entry<Vec3i, String> e : blocks.entrySet()) {
            rotated.put(e.getKey().rotateY(q), e.getValue());
        }
        return new IslandTemplate(
                id,
                biomeTag,
                rotated,
                rot(spawn, q),
                rot(anchor, q),
                rot(generator, q),
                rot(alternateSocket, q),
                rot(shop, q));
    }

    public IslandTemplate mirrorX() {
        Map<Vec3i, String> mirrored = new LinkedHashMap<>(blocks.size());
        for (Map.Entry<Vec3i, String> e : blocks.entrySet()) {
            mirrored.put(e.getKey().mirrorX(), e.getValue());
        }
        return new IslandTemplate(
                id,
                biomeTag,
                mirrored,
                mx(spawn),
                mx(anchor),
                mx(generator),
                mx(alternateSocket),
                mx(shop));
    }

    public IslandTemplate mirrorZ() {
        Map<Vec3i, String> mirrored = new LinkedHashMap<>(blocks.size());
        for (Map.Entry<Vec3i, String> e : blocks.entrySet()) {
            mirrored.put(e.getKey().mirrorZ(), e.getValue());
        }
        return new IslandTemplate(
                id,
                biomeTag,
                mirrored,
                mz(spawn),
                mz(anchor),
                mz(generator),
                mz(alternateSocket),
                mz(shop));
    }

    /** Materialize this template translated to an absolute world origin. */
    public Map<Vec3i, String> placeAt(Vec3i origin) {
        Map<Vec3i, String> out = new LinkedHashMap<>(blocks.size());
        for (Map.Entry<Vec3i, String> e : blocks.entrySet()) {
            out.put(origin.add(e.getKey()), e.getValue());
        }
        return out;
    }

    private static Vec3i rot(Vec3i v, int q) { return v == null ? null : v.rotateY(q); }
    private static Vec3i mx(Vec3i v) { return v == null ? null : v.mirrorX(); }
    private static Vec3i mz(Vec3i v) { return v == null ? null : v.mirrorZ(); }
}
