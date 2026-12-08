package com.comp4348.store.orderinitiation.service;

import com.comp4348.store.orderinitiation.domain.Product;
import com.comp4348.store.orderinitiation.repository.ProductRepository;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataAccessException;
import org.springframework.data.domain.Sort;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Supplier;

@Component
public class ProductMetadataCache {
    public record Info(Long id, String name, BigDecimal price) {
        static Info from(Product p) { return new Info(p.getId(), p.getName(), p.getPrice()); }
    }

    private static final String PREFIX = "montclaire:product:v1:";
    private static final String LIST = PREFIX + "list";
    private static final TypeReference<List<Info>> TYPE = new TypeReference<>() {};
    private final DefaultRedisScript<Long> publish = new DefaultRedisScript<>();
    private final Object[] locks = new Object[64];
    private final ProductRepository products;
    private final StringRedisTemplate redis;
    private final ObjectMapper json;
    private final MeterRegistry metrics;
    private final boolean enabled;

    public ProductMetadataCache(ProductRepository products, StringRedisTemplate redis, ObjectMapper json,
                                MeterRegistry metrics, @Value("${store.catalog.cache-enabled:true}") boolean enabled) {
        this.products = products;
        this.redis = redis;
        this.json = json;
        this.metrics = metrics;
        this.enabled = enabled;
        publish.setLocation(new ClassPathResource("publish-catalog.lua"));
        publish.setResultType(Long.class);
        Arrays.setAll(locks, i -> new Object());
    }

    public List<Info> list() {
        return read(LIST, () -> products.findAll(Sort.by("id")).stream().map(Info::from).toList());
    }

    public Optional<Info> detail(long id) {
        return read(PREFIX + "detail:" + id, () -> products.findById(id).map(Info::from).stream().toList())
                .stream().findFirst();
    }

    private List<Info> read(String key, Supplier<List<Info>> load) {
        if (!enabled) return load.get();
        String cached;
        try {
            cached = redis.opsForValue().get(key);
            if (cached != null) {
                List<Info> result = json.readValue(cached, TYPE);
                count("hit");
                return result;
            }
        } catch (DataAccessException | JsonProcessingException unavailable) {
            count("fallback");
            return load.get();
        }

        count("miss");
        // A bounded set of stripes coalesces simultaneous rebuilds within each application instance.
        synchronized (locks[Math.floorMod(key.hashCode(), locks.length)]) {
            try {
                cached = redis.opsForValue().get(key);
                if (cached != null) return json.readValue(cached, TYPE);
            } catch (DataAccessException | JsonProcessingException unavailable) {
                count("fallback");
                return load.get();
            }
            String leaseKey = key + ":loading";
            String token = UUID.randomUUID().toString();
            boolean ownsLease;
            try {
                ownsLease = Boolean.TRUE.equals(redis.opsForValue().setIfAbsent(leaseKey, token, Duration.ofSeconds(5)));
            } catch (DataAccessException unavailable) {
                count("fallback");
                return load.get();
            }
            List<Info> result = load.get();
            if (!ownsLease) return result;
            long ttl = result.isEmpty() ? 20 : 240;
            ttl += ThreadLocalRandom.current().nextLong(result.isEmpty() ? 11 : 121);
            try {
                redis.execute(publish, List.of(leaseKey, key), token, Long.toString(ttl), json.writeValueAsString(result));
            } catch (DataAccessException | JsonProcessingException unavailable) {
                count("write_failure");
            }
            return result;
        }
    }

    public void invalidate(long id) {
        try {
            String detail = PREFIX + "detail:" + id;
            redis.delete(List.of(LIST, LIST + ":loading", detail, detail + ":loading"));
        } catch (DataAccessException unavailable) {
            count("eviction_failure");
        }
    }

    private void count(String result) {
        metrics.counter("montclaire.cache.reads", "result", result).increment();
    }
}
