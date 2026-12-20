package com.ruoyi.zhishan.common;

import java.util.*; import java.util.function.Supplier;

/** In-memory idempotency-key guard; one execution per key, same result for repeats. */
public final class IdempotencyStore {
    private final Map<String,Object> values=new HashMap<>(); private final Set<String> inFlight=new HashSet<>();
    public synchronized <T> T executeOnce(String key, Supplier<T> action) {
        if (key==null || key.isBlank()) throw new IllegalArgumentException("idempotency key required");
        if (values.containsKey(key)) { @SuppressWarnings("unchecked") T cached=(T)values.get(key); return cached; }
        if (inFlight.contains(key)) throw new IllegalStateException("idempotency request in progress");
        inFlight.add(key); try { T result=Objects.requireNonNull(action.get()); values.put(key,result); return result; } finally { inFlight.remove(key); }
    }
    public int size() { return values.size(); }
}
