package pdfreader.core;

import java.awt.image.BufferedImage;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.LongSupplier;

/**
 * Cache LRU delle pagine renderizzate con budget di memoria (byte): quando si
 * supera il budget (impostazione cache_pagine_mb) vengono eliminate le pagine
 * usate meno di recente. Così la RAM resta sotto controllo anche su PC con
 * poca memoria. Thread-safe.
 */
public class PageCache {

    private static final int MAX_ENTRIES = 12; // limite di pagine in cache oltre il budget byte

    private final LongSupplier maxBytes;
    private final Map<String, BufferedImage> map = new LinkedHashMap<>(16, 0.75f, true);
    private long bytes;

    public PageCache(LongSupplier maxBytes) {
        this.maxBytes = maxBytes;
    }

    public synchronized BufferedImage get(String key) {
        return map.get(key);
    }

    public synchronized void put(String key, BufferedImage img) {
        if (img == null) {
            return;
        }
        BufferedImage old = map.put(key, img);
        if (old != null) {
            bytes -= sizeOf(old);
        }
        bytes += sizeOf(img);
        evict();
    }

    private void evict() {
        long max = maxBytes.getAsLong();
        var it = map.entrySet().iterator();
        while ((bytes > max || map.size() >= MAX_ENTRIES) && map.size() > 1 && it.hasNext()) {
            var e = it.next();
            bytes -= sizeOf(e.getValue());
            it.remove();
        }
    }

    public synchronized void clear() {
        map.clear();
        bytes = 0;
    }

    public synchronized long bytes() {
        return bytes;
    }

    public synchronized int size() {
        return map.size();
    }

    /** Stima RAM: 4 byte per pixel (RGB). */
    public static long sizeOf(BufferedImage img) {
        return 4L * img.getWidth() * img.getHeight();
    }
}
