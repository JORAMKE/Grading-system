package ke.ac.kyu.grade.api;

import java.rmi.Remote;
import java.rmi.RemoteException;

/** Callback interface. The student client exports an implementation; the server holds only its stub. */
public interface StudentListener extends Remote {
    void markPublished(String unitCode) throws RemoteException;
}
