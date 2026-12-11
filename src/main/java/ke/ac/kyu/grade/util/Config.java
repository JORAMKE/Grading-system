package ke.ac.kyu.grade.util;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/**
 * All host names, ports and tunables come from here: nothing is hard-coded in the classes.
 * Precedence: explicit overrides (tests) > -Dkey=value > environment > config.properties > built-in defaults.
 */
public final class Config {
    private final Properties props = new Properties();
    private final Properties overrides = new Properties();
    private final boolean useSystemProps;

    private Config(boolean useSystemProps) {
        this.useSystemProps = useSystemProps;
        props.setProperty("registry.host", "localhost");
        props.setProperty("registry.port", "1099");
        props.setProperty("service.name", "GradeService");
        props.setProperty("server.hostname", "");          // java.rmi.server.hostname (set on LAN servers)
        props.setProperty("server.port", "0");             // 0 = anonymous port for the exported object
        props.setProperty("lease.default.ms", "600000");
        props.setProperty("lease.max.ms", "86400000");
        props.setProperty("lease.purge.ms", "30000");
        props.setProperty("notifier.threads", "20");
        props.setProperty("request.cache.size", "10000");
        props.setProperty("mark.min", "0");
        props.setProperty("mark.max", "100");
        props.setProperty("storage.type", "memory");
        props.setProperty("database.url", "jdbc:mysql://127.0.0.1:3306/kyu_campus_grade");
        props.setProperty("database.username", "");
        props.setProperty("database.password", "");
        props.setProperty("database.pool.max-size", "10");
        props.setProperty("database.connection-timeout.ms", "3000");
        props.setProperty("database.initialization-timeout.ms", "5000");
        props.setProperty("client.timeout.ms", "3000");
        props.setProperty("client.retries", "3");
        props.setProperty("client.backoff.ms", "300");
        props.setProperty("log.file", "logs/kyu.log");
        // simulation knobs used only by tests and benchmarks (all 0 = off)
        props.setProperty("sim.cpu.ms", "0");
        props.setProperty("sim.io.ms", "0");
        props.setProperty("sim.submit.delay.ms", "0");
        props.setProperty("sim.submit.delay.count", "0");
    }

    /** Loads defaults, then config.properties (or -Dkyu.config=path) if it exists. */
    public static Config load() {
        Config c = new Config(true);
        Path file = Path.of(System.getProperty("kyu.config", "config.properties"));
        if (Files.isRegularFile(file)) {
            try (InputStream in = Files.newInputStream(file)) {
                c.props.load(in);
            } catch (IOException e) {
                throw new IllegalStateException("Cannot read " + file, e);
            }
        }
        return c;
    }

    /** For tests: defaults plus key,value,key,value... overrides (system properties are ignored). */
    public static Config of(String... keyValues) {
        Config c = new Config(false);
        for (int i = 0; i + 1 < keyValues.length; i += 2) c.overrides.setProperty(keyValues[i], keyValues[i + 1]);
        return c;
    }

    public String get(String key) {
        String v = overrides.getProperty(key);
        if (v != null) return v;
        if (useSystemProps) {
            v = System.getProperty(key);
            if (v != null) return v;
            String environmentKey = switch (key) {
                case "storage.type" -> "KYU_STORAGE";
                case "database.url" -> "KYU_DB_URL";
                case "database.username" -> "KYU_DB_USER";
                case "database.password" -> "KYU_DB_PASSWORD";
                default -> null;
            };
            if (environmentKey != null) {
                v = System.getenv(environmentKey);
                if (v != null) return v;
            }
        }
        return props.getProperty(key, "");
    }

    public int getInt(String key) { return Integer.parseInt(get(key).trim()); }
    public long getLong(String key) { return Long.parseLong(get(key).trim()); }
}
