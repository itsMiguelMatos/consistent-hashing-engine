package engine;
import java.io.*;
import java.nio.file.*;
import java.util.*;

public final class ReviewRegression {
    private static void check(boolean condition) { if (!condition) throw new AssertionError("Regression check failed"); }
    public static void main(String[] args) throws Exception {
        var ring = new HashRing(128);
        ring.add("a"); ring.add("b", 3); ring.add("c");
        var keys = java.util.stream.IntStream.range(0,10000).mapToObj(i -> "key:"+i).toList();
        var distribution = ring.distribution(keys);
        check(distribution.get("b") > distribution.get("a"));
        var before = new HashMap<String,String>();
        for (String key : keys) {
            var replicas = ring.locateReplicas(key, 4);
            check(replicas.size() == 3 && new HashSet<>(replicas).size() == 3);
            check(replicas.get(0).equals(ring.locate(key).orElseThrow()));
            before.put(key, replicas.get(0));
        }
        ring.remove("b");
        for (String key : keys) if (!before.get(key).equals("b")) check(ring.locate(key).orElseThrow().equals(before.get(key)));
    }
}
