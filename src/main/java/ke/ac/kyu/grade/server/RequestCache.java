package ke.ac.kyu.grade.server;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

/** Remembers recent request ids (bounded LRU) so a retried request is recognised as a duplicate. */
public final class RequestCache {
    private final Set<String> seen;

    public RequestCache(int capacity) {
        this.seen = Collections.newSetFromMap(Collections.synchronizedMap(
                new LinkedHashMap<String, Boolean>(16, 0.75f, false) {
                    private static final long serialVersionUID = 1L;
                    @Override protected boolean removeEldestEntry(Map.Entry<String, Boolean> e) {
                        return size() > capacity;
                    }
                }));
    }

    /** Atomic: returns true for exactly one caller per id. */
    public boolean firstTime(String requestId) { return seen.add(requestId); }

    public void forget(String requestId) { seen.remove(requestId); }
}
