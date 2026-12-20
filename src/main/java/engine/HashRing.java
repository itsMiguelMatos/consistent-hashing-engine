package engine;
import java.nio.*;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.util.*;

public final class HashRing {
    private final NavigableMap<Long, String> ring = new TreeMap<>(Long::compareUnsigned);
    private final Map<String, List<Long>> nodes = new HashMap<>();
    private final int replicas;
    public HashRing(int replicas) {
        if (replicas < 1 || replicas > 100000) throw new IllegalArgumentException("replicas");
        this.replicas = replicas;
    }
    private static long hash(String key) {
        try { return ByteBuffer.wrap(MessageDigest.getInstance("SHA-256")
            .digest(key.getBytes(StandardCharsets.UTF_8))).getLong(); }
        catch (NoSuchAlgorithmException e) { throw new AssertionError(e); }
    }
    public synchronized void add(String node) {
        Objects.requireNonNull(node);
        if (nodes.containsKey(node)) return;
        List<Long> positions = new ArrayList<>();
        Set<Long> pending = new HashSet<>();
        for (int i=0; i<replicas; i++) {
            long p = hash(node.length()+":"+node+":"+i);
            if (ring.containsKey(p) || !pending.add(p)) throw new IllegalStateException("Hash collision");
            positions.add(p);
        }
        positions.forEach(p -> ring.put(p,node)); nodes.put(node,positions);
    }
    public synchronized void remove(String node) {
        List<Long> positions = nodes.remove(node);
        if (positions != null) positions.forEach(ring::remove);
    }
    public synchronized Optional<String> locate(String key) {
        if (ring.isEmpty()) return Optional.empty();
        var e = ring.ceilingEntry(hash(key));
        return Optional.of((e == null ? ring.firstEntry() : e).getValue());
    }
    public synchronized Map<String, Long> distribution(Collection<String> keys) {
        Map<String, Long> result = new TreeMap<>();
        nodes.keySet().forEach(n -> result.put(n,0L));
        for (String key : keys) locate(key).ifPresent(n -> result.merge(n,1L,Long::sum));
        return Collections.unmodifiableMap(result);
    }
}
