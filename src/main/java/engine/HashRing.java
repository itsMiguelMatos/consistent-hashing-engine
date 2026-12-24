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
        add(node, 1);
    }
    public synchronized void add(String node, int weight) {
        Objects.requireNonNull(node);
        if (weight < 1 || (long) weight * replicas > 100000) throw new IllegalArgumentException("weight");
        if (nodes.containsKey(node)) return;
        List<Long> positions = new ArrayList<>();
        Set<Long> pending = new HashSet<>();
        for (int i=0; i<replicas * weight; i++) {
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
    public synchronized List<String> locateReplicas(String key, int count) {
        Objects.requireNonNull(key);
        if (count < 1) throw new IllegalArgumentException("count");
        int target = Math.min(count, nodes.size());
        if (target == 0) return List.of();
        long position = hash(key);
        Set<String> selected = new LinkedHashSet<>();
        for (String node : ring.tailMap(position, true).values()) {
            selected.add(node);
            if (selected.size() == target) return List.copyOf(selected);
        }
        for (String node : ring.headMap(position, false).values()) {
            selected.add(node);
            if (selected.size() == target) break;
        }
        return List.copyOf(selected);
    }
    public synchronized Map<String,Double> ownership(){
        var result=new TreeMap<String,Double>();
        nodes.keySet().forEach(n->result.put(n,0.0));
        if(ring.isEmpty())return Collections.unmodifiableMap(result);
        long previous=ring.lastKey();
        for(var entry:ring.entrySet()){
            long distance=entry.getKey()-previous;
            double fraction=ring.size()==1?1.0:Math.scalb((double)(distance>>>1)*2+(distance&1),-64);
            result.merge(entry.getValue(),fraction,Double::sum);
            previous=entry.getKey();
        }
        return Collections.unmodifiableMap(result);
    }
    public synchronized Map<String, Long> distribution(Collection<String> keys) {
        Map<String, Long> result = new TreeMap<>();
        nodes.keySet().forEach(n -> result.put(n,0L));
        for (String key : keys) locate(key).ifPresent(n -> result.merge(n,1L,Long::sum));
        return Collections.unmodifiableMap(result);
    }
}
