package com.shiftmate.config;

import com.shiftmate.core.MatchingStrategy;
import com.shiftmate.core.QrTokenCodec;
import com.shiftmate.core.WeightedMatchingStrategy;
import java.nio.charset.StandardCharsets;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

@Configuration
public class BeansConfig {

    @Bean
    public QrTokenCodec qrTokenCodec(AppProperties props) {
        return new QrTokenCodec(props.qr().secret().getBytes(StandardCharsets.UTF_8), props.qr().periodSeconds());
    }

    @Bean
    public MatchingStrategy matchingStrategy() {
        return new WeightedMatchingStrategy();
    }

    /** Thread pool for @Async work (emails, push notifications) so requests don't wait on them. */
    @Bean(name = "taskExecutor")
    public ThreadPoolTaskExecutor taskExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(4);
        executor.setMaxPoolSize(8);
        executor.setQueueCapacity(500);
        executor.setThreadNamePrefix("async-");
        return executor;
    }
}
