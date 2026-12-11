package ke.ac.kyu.grade.server;

import ke.ac.kyu.grade.api.*;
import ke.ac.kyu.grade.util.Config;
import ke.ac.kyu.grade.util.FailureLogger;

import java.lang.management.ManagementFactory;
import java.lang.management.ThreadMXBean;
import java.rmi.RemoteException;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Server-side implementation. No method is 'synchronized': the store is lock-free per operation and
 * publishMarks only takes a snapshot, then hands callbacks to the Notifier pool. So no lock is ever held
 * during a remote callback, which is the fix for the Section 4.2 deadlock.
 */
public class GradeServiceImpl implements GradeService, AutoCloseable {
    private final FailureLogger log;
    private final MarkRepository store;
    private final SubscriptionManager subscriptions = new SubscriptionManager();
    private final Notifier notifier;
    private final RequestCache requests;
    private final ScheduledExecutorService janitor;
    private final long defaultLease, maxLease;
    private final long simCpuMs, simIoMs, simSubmitDelayMs;
    private final AtomicInteger simSubmitDelaysLeft;
    private final AtomicInteger duplicates = new AtomicInteger();

    public GradeServiceImpl(Config cfg, FailureLogger log) {
        this.log = log;
        int markMin = cfg.getInt("mark.min");
        int markMax = cfg.getInt("mark.max");
        this.store = switch (cfg.get("storage.type").trim().toLowerCase()) {
            case "mysql" -> new JdbcMarkStore(cfg, markMin, markMax);
            case "memory" -> new MarkStore(markMin, markMax);
            default -> throw new IllegalArgumentException("Unsupported storage.type: " + cfg.get("storage.type"));
        };
        this.notifier = new Notifier(cfg.getInt("notifier.threads"), subscriptions, log);
        this.requests = new RequestCache(cfg.getInt("request.cache.size"));
        this.defaultLease = cfg.getLong("lease.default.ms");
        this.maxLease = cfg.getLong("lease.max.ms");
        this.simCpuMs = cfg.getLong("sim.cpu.ms");
        this.simIoMs = cfg.getLong("sim.io.ms");
        this.simSubmitDelayMs = cfg.getLong("sim.submit.delay.ms");
        this.simSubmitDelaysLeft = new AtomicInteger(cfg.getInt("sim.submit.delay.count"));
        long purge = cfg.getLong("lease.purge.ms");
        this.janitor = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "lease-janitor"); t.setDaemon(true); return t; });
        janitor.scheduleWithFixedDelay(() -> {
            int n = subscriptions.purgeExpired();
            if (n > 0) log.info("lease", "expired " + n + " subscription(s)");
        }, purge, purge, TimeUnit.MILLISECONDS);
    }

    @Override
    public void submitMark(String studentId, String unitCode, int mark) throws RemoteException, GradeException {
        submitMark(UUID.randomUUID().toString(), studentId, unitCode, mark);
    }

    @Override
    public void submitMark(String requestId, String studentId, String unitCode, int mark)
            throws RemoteException, GradeException {
        store.validate(studentId, unitCode, mark);                  // invalid input is never remembered
        if (requestId == null || requestId.isBlank()) throw new InvalidMarkException("Missing request id");
        if (!requests.firstTime(requestId)) {                       // retry of something already applied
            duplicates.incrementAndGet();
            log.info("server", "duplicate request " + requestId + " ignored (applied once)");
            return;
        }
        try {
            store.put(studentId, unitCode, mark);
        } catch (MarkRepositoryException e) {
            requests.forget(requestId);
            log.warn("server", "MySQL grade write failed", e);
            throw new RemoteException("Grade storage is unavailable", e);
        }
        log.info("server", "submitMark " + studentId + "/" + unitCode + "=" + mark + " req=" + requestId);
        sleepSimulatedSubmitDelay();                                // reply is delayed AFTER the mark is stored
    }

    @Override
    public int getMark(String studentId, String unitCode) throws RemoteException, GradeException {
        simulateWork();
        try {
            return store.get(studentId, unitCode);
        } catch (MarkRepositoryException e) {
            log.warn("server", "MySQL grade read failed", e);
            throw new RemoteException("Grade storage is unavailable", e);
        }
    }

    @Override
    public void publishMarks(String unitCode) throws RemoteException, GradeException {
        try {
            publish(unitCode);
        } catch (MarkRepositoryException e) {
            log.warn("server", "MySQL grade lookup for publishing failed", e);
            throw new RemoteException("Grade storage is unavailable", e);
        }
    }

    /** Same as publishMarks but returns the futures so tests can wait for the callbacks. */
    public List<Future<?>> publish(String unitCode) throws InvalidMarkException {
        if (unitCode == null || unitCode.isBlank()) throw new InvalidMarkException("Unit code is blank");
        List<SubscriptionManager.Lease> targets = new ArrayList<>();
        for (String sid : store.studentsWithMarks(unitCode)) {      // snapshot, no lock
            SubscriptionManager.Lease l = subscriptions.activeLease(sid);
            if (l != null) targets.add(l);
        }
        log.info("server", "publishMarks " + unitCode + ": notifying " + targets.size() + " subscriber(s)");
        return notifier.dispatch(unitCode, targets);                // returns immediately
    }

    @Override
    public void subscribe(String studentId, StudentListener listener) throws RemoteException {
        subscribe(studentId, listener, defaultLease);
    }

    @Override
    public long subscribe(String studentId, StudentListener listener, long leaseMillis) throws RemoteException {
        long granted = Math.max(1, Math.min(leaseMillis, maxLease));
        subscriptions.subscribe(studentId, listener, granted);
        log.info("server", "subscribe " + studentId + " lease=" + granted + "ms");
        return granted;
    }

    @Override
    public void unsubscribe(String studentId) throws RemoteException {
        boolean had = subscriptions.unsubscribe(studentId);
        log.info("server", "unsubscribe " + studentId + (had ? "" : " (was not subscribed)"));
    }

    // ---- accessors for tests ----
    public int submittedCount() { return store.submittedCount(); }
    public int duplicateCount() { return duplicates.get(); }
    public int subscriptionCount() { return subscriptions.size(); }
    public int purgeExpired() { return subscriptions.purgeExpired(); }

    // ---- simulation (benchmarks / fault tests only; all zero in normal runs) ----
    private void simulateWork() {
        try {
            if (simCpuMs > 0) {
                ThreadMXBean mx = ManagementFactory.getThreadMXBean();
                long end = mx.getCurrentThreadCpuTime() + simCpuMs * 1_000_000L;
                while (mx.getCurrentThreadCpuTime() < end) { /* burn CPU time, not wall time */ }
            }
            if (simIoMs > 0) Thread.sleep(simIoMs);
        } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
    }

    private void sleepSimulatedSubmitDelay() {
        if (simSubmitDelayMs > 0 && simSubmitDelaysLeft.getAndUpdate(n -> n > 0 ? n - 1 : 0) > 0) {
            try { Thread.sleep(simSubmitDelayMs); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
        }
    }

    @Override public void close() { janitor.shutdownNow(); notifier.close(); store.close(); }
}
