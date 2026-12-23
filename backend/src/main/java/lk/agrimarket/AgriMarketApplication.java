package lk.agrimarket;

import lk.agrimarket.config.AppProps;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.security.servlet.UserDetailsServiceAutoConfiguration;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication(exclude = UserDetailsServiceAutoConfiguration.class)
@EnableScheduling
@EnableJpaRepositories(considerNestedRepositories = true)
@EnableConfigurationProperties(AppProps.class)
public class AgriMarketApplication {
    public static void main(String[] args) {
        SpringApplication.run(AgriMarketApplication.class, args);
    }
}
