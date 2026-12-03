package com.travel.telemetry;

import com.mongodb.ConnectionString;
import com.mongodb.MongoClientSettings;
import com.mongodb.client.MongoClient;
import com.mongodb.client.MongoClients;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.scheduling.annotation.EnableScheduling;

import java.util.concurrent.TimeUnit;

@Configuration
@EnableScheduling
public class TelemetryConfig {

    /**
     * Chỉ tạo MongoClient khi telemetry.enabled=true (tắt ở test).
     * Timeout ngắn (1s-2s) và pool nhỏ (5) để MongoDB sập không làm treo luồng chính.
     */
    @Bean(destroyMethod = "close")
    @Profile("!test")
    @ConditionalOnProperty(name = "telemetry.enabled", havingValue = "true")
    MongoClient telemetryMongoClient(@Value("${telemetry.uri}") String uri) {
        return MongoClients.create(
                MongoClientSettings.builder().applyConnectionString(new ConnectionString(uri))
                        .applyToClusterSettings(s -> s.serverSelectionTimeout(1500, TimeUnit.MILLISECONDS)).applyToSocketSettings(s ->
                                s.connectTimeout(1000, TimeUnit.MILLISECONDS).readTimeout(2000, TimeUnit.MILLISECONDS)
                        )
                        .applyToConnectionPoolSettings(s -> s.maxSize(5))
                        .writeConcern(com.mongodb.WriteConcern.MAJORITY.withJournal(true)).retryWrites(true).build()
        );
    }
}
