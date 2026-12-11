package ke.ac.kyu.grade.server;

import ke.ac.kyu.grade.api.StudentListener;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.LongSupplier;

/** Subscriptions with leases: a subscription silently expires unless the client renews it. */
public final class SubscriptionManager {
    public record Lease(String studentId, StudentListener listener, long expiresAtMillis) { }

    private final Map<String, Lease> leases = new ConcurrentHashMap<>();
    private final LongSupplier clock;

    public SubscriptionManager() { this(System::currentTimeMillis); }
    public SubscriptionManager(LongSupplier clock) { this.clock = clock; }

    public void subscribe(String studentId, StudentListener listener, long leaseMillis) {
        leases.put(studentId, new Lease(studentId, listener, clock.getAsLong() + leaseMillis));
    }

    public boolean unsubscribe(String studentId) { return leases.remove(studentId) != null; }

    /** Removes exactly this lease (a newer renewal by the same student is kept). */
    public boolean remove(Lease lease) { return leases.remove(lease.studentId(), lease); }

    /** The live lease for a student, or null if none/expired (expired ones are dropped on the spot). */
    public Lease activeLease(String studentId) {
        Lease l = leases.get(studentId);
        if (l == null) return null;
        if (l.expiresAtMillis() <= clock.getAsLong()) { leases.remove(studentId, l); return null; }
        return l;
    }

    public int purgeExpired() {
        long now = clock.getAsLong();
        int before = leases.size();
        leases.values().removeIf(l -> l.expiresAtMillis() <= now);
        return before - leases.size();
    }

    public int size() { return leases.size(); }
}
