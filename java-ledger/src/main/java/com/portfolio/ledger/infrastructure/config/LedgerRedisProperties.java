package com.portfolio.ledger.infrastructure.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.ArrayList;
import java.util.List;

@ConfigurationProperties(prefix = "ledger.redis")
public class LedgerRedisProperties {

    private String primaryAddress;
    private List<String> redlockAddresses = new ArrayList<>();

    public String getPrimaryAddress() {
        return primaryAddress;
    }

    public void setPrimaryAddress(String primaryAddress) {
        this.primaryAddress = primaryAddress;
    }

    public List<String> getRedlockAddresses() {
        return redlockAddresses;
    }

    public void setRedlockAddresses(List<String> redlockAddresses) {
        this.redlockAddresses = redlockAddresses;
    }
}
