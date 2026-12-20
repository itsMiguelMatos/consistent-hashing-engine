# Consistent hashing engine

Changing the number of servers in a modulo-based partitioner can invalidate most existing assignments. A hash ring instead assigns a key to the next clockwise virtual node. Removing a server transfers only the intervals it owned.

```text
        key hash
           |
           v
    A ---- B ---- C ---- A
           ^
       successor
```

Each physical server contributes multiple positions to an unsigned 64-bit ring. SHA-256 supplies deterministic positions, and a TreeMap provides successor lookup with wraparound.

## Example

```java
var ring = new engine.HashRing(128);
ring.add("cache-a");
ring.add("cache-b");
ring.add("cache-c");
var before = ring.locate("customer:42");
ring.remove("cache-b");
var after = ring.locate("customer:42");
System.out.println(before + " -> " + after);
System.out.println(ring.distribution(java.util.List.of("a","b","c")));
```

Virtual nodes reduce imbalance statistically; they do not guarantee equal load. A collision is rejected before any positions are inserted. Synchronization makes membership changes atomic relative to lookups.

For V virtual nodes, lookup costs O(log V); adding or removing R positions costs O(R log V). Storage costs O(V).

This is a placement library, not a distributed cache. It does not migrate data, replicate records, detect network failures or coordinate membership between processes. Removing a node models a membership change, not a failure detector.

Build: `mvn package` with Java 17.
