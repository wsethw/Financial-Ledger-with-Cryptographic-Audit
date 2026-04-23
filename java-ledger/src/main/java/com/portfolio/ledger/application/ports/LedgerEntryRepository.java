package com.portfolio.ledger.application.ports;

import com.portfolio.ledger.domain.entry.LedgerEntry;

import java.util.Collection;

public interface LedgerEntryRepository {

    void saveAll(Collection<LedgerEntry> entries);
}
