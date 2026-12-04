package com.amlve.teach.ppt;

import com.amlve.teach.config.TeachPptProperties;
import com.amlve.teach.dto.response.DeckPreviewResponse;
import org.springframework.stereotype.Component;

import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 预览结果本机缓存。key = recordId:renderVersion:themeCode:themeVersion:deckHash。
 * 只缓存成功结果，错误不缓存；TTL 与容量从 teach.ppt.preview 配置读取。
 * 多实例允许各自计算（只读接口，TTL 内最坏看到旧主题/旧 IR，可接受）。
 */
@Component
public class PreviewCache {

    private final TeachPptProperties properties;

    private final LinkedHashMap<String, CacheEntry> cache;

    private record CacheEntry(DeckPreviewResponse value, long expireAt) {}

    public PreviewCache(TeachPptProperties properties) {
        this.properties = properties;
        int maxSize = Math.max(1, properties.getPreview().getCacheSize());
        this.cache = new LinkedHashMap<>(16, 0.75f, true) {
            @Override
            protected boolean removeEldestEntry(Map.Entry<String, CacheEntry> eldest) {
                return size() > maxSize;
            }
        };
    }

    public static String key(Long recordId, String themeCode, int themeVersion, String deckHash) {
        return recordId + ":" + themeCode + ":" + themeVersion + ":" + deckHash;
    }

    public synchronized DeckPreviewResponse get(String key) {
        CacheEntry entry = cache.get(key);
        if (entry == null) {
            return null;
        }
        if (System.currentTimeMillis() > entry.expireAt()) {
            cache.remove(key);
            return null;
        }
        return entry.value();
    }

    public synchronized void put(String key, DeckPreviewResponse value) {
        long ttlMillis = properties.getPreview().getCacheTtlSeconds() * 1000;
        cache.put(key, new CacheEntry(value, System.currentTimeMillis() + ttlMillis));
    }

    /** 主题保存/停用后失效所有引用该主题的预览缓存（key 含 themeCode 段） */
    public synchronized void evictTheme(String themeCode) {
        String marker = ":" + themeCode + ":";
        Iterator<String> iterator = cache.keySet().iterator();
        while (iterator.hasNext()) {
            if (iterator.next().contains(marker)) {
                iterator.remove();
            }
        }
    }

    /** IR 回填/文件补生成后失效该记录的全部缓存 */
    public synchronized void evictRecord(Long recordId) {
        String prefix = recordId + ":";
        Iterator<String> iterator = cache.keySet().iterator();
        while (iterator.hasNext()) {
            if (iterator.next().startsWith(prefix)) {
                iterator.remove();
            }
        }
    }
}