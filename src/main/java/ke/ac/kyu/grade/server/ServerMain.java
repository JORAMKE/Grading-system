package ke.ac.kyu.grade.server;

import ke.ac.kyu.grade.api.GradeService;
import ke.ac.kyu.grade.util.Config;
import ke.ac.kyu.grade.util.FailureLogger;

import java.rmi.registry.LocateRegistry;
import java.rmi.registry.Registry;
import java.rmi.server.UnicastRemoteObject;

/** Exports GradeServiceImpl and binds it in the registry (the registry must run on this machine). */
public final class ServerMain {
    public static void main(String[] args) throws Exception {
        Config cfg = Config.load();
        String hostname = cfg.get("server.hostname");
        if (!hostname.isBlank()) System.setProperty("java.rmi.server.hostname", hostname);
        FailureLogger log = new FailureLogger(cfg.get("log.file"));

        GradeServiceImpl impl = new GradeServiceImpl(cfg, log);
        GradeService stub = (GradeService) UnicastRemoteObject.exportObject(impl, cfg.getInt("server.port"));
        Registry registry = LocateRegistry.getRegistry(cfg.get("registry.host"), cfg.getInt("registry.port"));
        String name = cfg.get("service.name");
        registry.rebind(name, stub);
        log.info("server", name + " bound in registry " + cfg.get("registry.host") + ":" + cfg.get("registry.port"));
        System.out.println(name + " bound");

        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            try { registry.unbind(name); } catch (Exception ignored) { }
            try { UnicastRemoteObject.unexportObject(impl, true); } catch (Exception ignored) { }
            impl.close();
        }));
        Thread.currentThread().join();
    }
}
