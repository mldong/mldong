package com.mldong.util;

import com.mldong.cache.CacheOperator;
import org.junit.Test;

import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;

public class RedisUtilListKeyTest {
    @Test
    public void singleObjectUsesCodeKey() {
        RecordingCache cache = new RecordingCache();

        RedisUtil.delayedDoubleRemove(cache, object -> true, new Dict("dict_a"), "code", 0);

        assertArrayEquals(new String[]{"dict_a"}, cache.removeCalls.get(0));
    }

    @Test
    public void listUsesEveryCodeKeyAndRunsFunctionOnce() {
        RecordingCache cache = new RecordingCache();
        AtomicInteger executions = new AtomicInteger();
        List<Dict> dicts = Arrays.asList(new Dict("dict_a"), new Dict("dict_b"));

        RedisUtil.delayedDoubleRemove(cache, object -> {
            executions.incrementAndGet();
            return true;
        }, dicts, "code", 0);

        assertArrayEquals(new String[]{"dict_a", "dict_b"}, cache.removeCalls.get(0));
        assertEquals(1, executions.get());
    }

    @Test
    public void iteratorStillUsesEveryCodeKey() {
        RecordingCache cache = new RecordingCache();
        Iterator<Dict> dicts = Arrays.asList(new Dict("dict_a"), new Dict("dict_b")).iterator();

        RedisUtil.delayedDoubleRemove(cache, object -> true, dicts, "code", 0);

        assertArrayEquals(new String[]{"dict_a", "dict_b"}, cache.removeCalls.get(0));
    }

    @Test
    public void emptyListDoesNotCreateNullKey() {
        RecordingCache cache = new RecordingCache();

        RedisUtil.delayedDoubleRemove(cache, object -> true, Collections.emptyList(), "code", 0);

        assertArrayEquals(new String[0], cache.removeCalls.get(0));
    }

    private static final class Dict {
        private final String code;

        private Dict(String code) {
            this.code = code;
        }
    }

    private static final class RecordingCache implements CacheOperator<Object> {
        private final List<String[]> removeCalls = new CopyOnWriteArrayList<>();

        @Override
        public void put(String key, Object value) {}

        @Override
        public void put(String key, Object value, Long timeoutSeconds) {}

        @Override
        public Object get(String key) {
            return null;
        }

        @Override
        public void remove(String... keys) {
            removeCalls.add(keys.clone());
        }

        @Override
        public Collection<String> getAllKeys() {
            return Collections.emptyList();
        }

        @Override
        public Collection<Object> getAllValues() {
            return Collections.emptyList();
        }

        @Override
        public Map<String, Object> getAllKeyValues() {
            return Collections.emptyMap();
        }

        @Override
        public String getCommonKeyPrefix() {
            return "sys_dict:";
        }
    }
}
