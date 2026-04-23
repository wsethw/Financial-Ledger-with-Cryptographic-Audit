package com.portfolio.ledger.infrastructure.config;

import org.redisson.Redisson;
import org.redisson.api.RedissonClient;
import org.redisson.config.Config;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;

@Configuration
@EnableConfigurationProperties({LedgerRedisProperties.class, LedgerLockProperties.class})
public class RedissonConfiguration {

    @Bean(destroyMethod = "shutdown")
    public List<RedissonClient> redissonClients(LedgerRedisProperties ledgerRedisProperties) {
        return ledgerRedisProperties.getRedlockAddresses()
                .stream()
                .map(address -> {
                    Config config = new Config();
                    config.useSingleServer().setAddress(address);
                    return Redisson.create(config);
                })
                .toList();
    }
}
