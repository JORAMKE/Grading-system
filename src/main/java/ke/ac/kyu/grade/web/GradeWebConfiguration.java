package ke.ac.kyu.grade.web;

import ke.ac.kyu.grade.client.RetryingProxy;
import ke.ac.kyu.grade.util.Config;
import ke.ac.kyu.grade.util.FailureLogger;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class GradeWebConfiguration {
    @Bean(destroyMethod = "close")
    RetryingProxy gradeServiceProxy() {
        Config config = Config.load();
        return new RetryingProxy(config, new FailureLogger(config.get("log.file")));
    }
}
