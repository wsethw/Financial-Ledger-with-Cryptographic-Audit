package com.portfolio.ledger.infrastructure.persistence.entity;

import com.portfolio.ledger.domain.account.Account;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.math.BigDecimal;
import java.util.UUID;

@Entity
@Table(name = "accounts", schema = "ledger")
public class AccountEntity {

    @Id
    @Column(nullable = false)
    private UUID id;

    @Column(nullable = false, precision = 19, scale = 4)
    private BigDecimal balance;

    @Version
    @Column(nullable = false)
    private Long version;

    protected AccountEntity() {
    }

    public AccountEntity(UUID id, BigDecimal balance, Long version) {
        this.id = id;
        this.balance = balance;
        this.version = version;
    }

    public static AccountEntity fromDomain(Account account) {
        return new AccountEntity(account.id(), account.balance(), account.version());
    }

    public Account toDomain() {
        return new Account(id, balance, version == null ? 0L : version);
    }
}
