package ke.ac.kyu.grade.api;

import java.rmi.Remote;
import java.rmi.RemoteException;

/**
 * Remote interface of the KYUCampusGrade service.
 *
 * The 3-argument submitMark and 2-argument subscribe are the methods given in the scenario.
 * The overloads add (a) a client-generated request id so a retried submitMark is applied once
 * (at-most-once, task 6.4) and (b) an explicit lease for a subscription (task 6.2).
 */
public interface GradeService extends Remote {

    void submitMark(String studentId, String unitCode, int mark)
            throws RemoteException, GradeException;

    /** Idempotent-by-id variant: the same requestId is applied at most once. */
    void submitMark(String requestId, String studentId, String unitCode, int mark)
            throws RemoteException, GradeException;

    int getMark(String studentId, String unitCode)
            throws RemoteException, GradeException;

    /** Starts asynchronous notification of subscribed students; returns without waiting for callbacks. */
    void publishMarks(String unitCode) throws RemoteException, GradeException;

    /** Subscribes with the server's default lease. */
    void subscribe(String studentId, StudentListener listener) throws RemoteException;

    /** Subscribes with a lease; returns the lease actually granted (ms). Re-subscribing renews it. */
    long subscribe(String studentId, StudentListener listener, long leaseMillis) throws RemoteException;

    void unsubscribe(String studentId) throws RemoteException;
}
