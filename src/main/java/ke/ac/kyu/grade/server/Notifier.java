package ke.ac.kyu.grade.server;

import ke.ac.kyu.grade.util.FailureLogger;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Sends markPublished callbacks from a separate thread pool (task 6.3). A dead or slow listener ties up
 * only one pool thread; it is logged, skipped and removed without stopping the others (task 6.2).
 */
public final class Notifier implements AutoCloseable {
    private final ExecutorService pool;
    private final SubscriptionManager subscriptions;
    private final FailureLogger log;

    public Notifier(int threads, SubscriptionManager subscriptions, FailureLogger log) {
        AtomicInteger n = new AtomicInteger();
        this.pool = Executors.newFixedThreadPool(threads, r -> {
            Thread t = new Thread(r, "notifier-" + n.incrementAndGet());
            t.setDaemon(true);
            return t;
        });
        this.subscriptions = subscriptions;
        this.log = log;
    }

    public List<Future<?>> dispatch(String unitCode, List<SubscriptionManager.Lease> targets) {
        List<Future<?>> futures = new ArrayList<>(targets.size());
        for (SubscriptionManager.Lease lease : targets) {
            futures.add(pool.submit(() -> {
                try {
                    lease.listener().markPublished(unitCode);          // remote callback, NO lock held
                    log.info("notifier", "delivered " + unitCode + " to " + lease.studentId());
                } catch (Exception e) {                                 // RemoteException or listener bug
                    subscriptions.remove(lease);
                    log.warn("notifier", "listener of " + lease.studentId()
                            + " unreachable; skipped and removed", e);
                }
            }));
        }
        return futures;
    }

    @Override public void close() { pool.shutdownNow(); }
}
