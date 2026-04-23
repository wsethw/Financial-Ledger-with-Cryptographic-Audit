package com.portfolio.ledger.application.usecase;

import com.portfolio.ledger.application.dto.CreditCommand;
import com.portfolio.ledger.application.dto.TransactionResponse;
import com.portfolio.ledger.application.mapper.TransactionResponseMapper;
import com.portfolio.ledger.application.ports.AccountLockManager;
import com.portfolio.ledger.application.ports.AccountRepository;
import com.portfolio.ledger.application.ports.LedgerEntryRepository;
import com.portfolio.ledger.application.ports.LedgerTransactionRepository;
import com.portfolio.ledger.domain.account.Account;
import com.portfolio.ledger.domain.entry.LedgerEntry;
import com.portfolio.ledger.domain.event.TransactionCompletedEvent;
import com.portfolio.ledger.domain.exception.AccountNotFoundException;
import com.portfolio.ledger.domain.transaction.LedgerTransaction;
import com.portfolio.ledger.domain.transaction.TransactionType;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.List;
import java.util.Objects;
import java.util.UUID;

import static org.slf4j.MDC.get;

@Component
public class CreditUseCase {

    private static final Logger log = LoggerFactory.getLogger(CreditUseCase.class);

    private final AccountRepository accountRepository;
    private final LedgerTransactionRepository ledgerTransactionRepository;
    private final LedgerEntryRepository ledgerEntryRepository;
    private final AccountLockManager accountLockManager;
    private final TransactionTemplate transactionTemplate;
    private final OptimisticConcurrencyExecutor concurrencyExecutor;
    private final ApplicationEventPublisher eventPublisher;

    public CreditUseCase(
            AccountRepository accountRepository,
            LedgerTransactionRepository ledgerTransactionRepository,
            LedgerEntryRepository ledgerEntryRepository,
            AccountLockManager accountLockManager,
            TransactionTemplate transactionTemplate,
            OptimisticConcurrencyExecutor concurrencyExecutor,
            ApplicationEventPublisher eventPublisher
    ) {
        this.accountRepository = accountRepository;
        this.ledgerTransactionRepository = ledgerTransactionRepository;
        this.ledgerEntryRepository = ledgerEntryRepository;
        this.accountLockManager = accountLockManager;
        this.transactionTemplate = transactionTemplate;
        this.concurrencyExecutor = concurrencyExecutor;
        this.eventPublisher = eventPublisher;
    }

    public TransactionResponse execute(CreditCommand command) {
        return concurrencyExecutor.execute("credit:" + command.accountId(), attempt -> {
            Account snapshot = attempt == 1 ? loadAccount(command.accountId()) : null;

            return accountLockManager.executeWithLocks(List.of(command.accountId()), () -> Objects.requireNonNull(
                    transactionTemplate.execute(status -> process(command, attempt == 1 ? snapshot : loadAccount(command.accountId()))),
                    "Credit transaction returned no result."
            ));
        });
    }

    private TransactionResponse process(CreditCommand command, Account account) {
        account.credit(command.amount());
        accountRepository.save(account);

        LedgerTransaction transaction = LedgerTransaction.pending(
                TransactionType.CREDIT,
                null,
                command.accountId(),
                command.amount(),
                null,
                get("requestId")
        );
        transaction.markCompleted();
        ledgerTransactionRepository.save(transaction);
        ledgerEntryRepository.saveAll(List.of(LedgerEntry.credit(transaction.id(), command.accountId(), command.amount())));

        eventPublisher.publishEvent(new TransactionCompletedEvent(
                transaction.id(),
                transaction.transactionType(),
                null,
                transaction.toAccountId(),
                transaction.amount(),
                transaction.status().name(),
                null,
                transaction.createdAt(),
                transaction.completedAt(),
                transaction.requestId()
        ));

        log.info("Credit completed for account {} amount {} transaction {}.", command.accountId(), command.amount(), transaction.id());
        return TransactionResponseMapper.toResponse(transaction);
    }

    private Account loadAccount(UUID accountId) {
        return accountRepository.findById(accountId).orElseThrow(() -> new AccountNotFoundException(accountId));
    }
}
