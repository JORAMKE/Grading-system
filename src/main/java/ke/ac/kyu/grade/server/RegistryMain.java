package ke.ac.kyu.grade.server;

import ke.ac.kyu.grade.util.Config;

import java.rmi.registry.LocateRegistry;
import java.rmi.registry.Registry;

/** Starts a stand-alone RMI registry on registry.port and keeps running. */
public final class RegistryMain {
    public static void main(String[] args) throws Exception {
        Config cfg = Config.load();
        int port = cfg.getInt("registry.port");
        Registry registry = LocateRegistry.createRegistry(port);
        System.out.println("registry ready on port " + port);
        Thread.currentThread().join();
        System.out.println(registry);   // keeps the reference reachable
    }
}
