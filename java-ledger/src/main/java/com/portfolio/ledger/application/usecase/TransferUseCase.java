package com.portfolio.ledger.application.usecase;

import com.portfolio.ledger.application.dto.TransactionResponse;
import com.portfolio.ledger.application.mapper.TransactionResponseMapper;
import com.portfolio.ledger.application.dto.TransferCommand;
import com.portfolio.ledger.application.ports.AccountLockManager;
import com.portfolio.ledger.application.ports.AccountRepository;
import com.portfolio.ledger.application.ports.IdempotencyStore;
import com.portfolio.ledger.application.ports.LedgerEntryRepository;
import com.portfolio.ledger.application.ports.LedgerTransactionRepository;
import com.portfolio.ledger.domain.account.Account;
import com.portfolio.ledger.domain.entry.LedgerEntry;
import com.portfolio.ledger.domain.event.TransactionCompletedEvent;
import com.portfolio.ledger.domain.exception.AccountNotFoundException;
import com.portfolio.ledger.domain.exception.DuplicateRequestInFlightException;
import com.portfolio.ledger.domain.exception.InvalidAmountException;
import com.portfolio.ledger.domain.exception.InsufficientFundsException;
import com.portfolio.ledger.domain.transaction.LedgerTransaction;
import com.portfolio.ledger.domain.transaction.TransactionType;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Duration;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

import static org.slf4j.MDC.get;

@Component
public class TransferUseCase {

    private static final Logger log = LoggerFactory.getLogger(TransferUseCase.class);

    private static final Duration PROCESSED_TTL = Duration.ofDays(7);
    private static final Duration PROCESSING_TTL = Duration.ofMinutes(5);

    private final AccountRepository accountRepository;
    private final LedgerTransactionRepository ledgerTransactionRepository;
    private final LedgerEntryRepository ledgerEntryRepository;
    private final AccountLockManager accountLockManager;
    private final IdempotencyStore idempotencyStore;
    private final TransactionTemplate transactionTemplate;
    private final OptimisticConcurrencyExecutor concurrencyExecutor;
    private final ApplicationEventPublisher eventPublisher;

    public TransferUseCase(
            AccountRepository accountRepository,
            LedgerTransactionRepository ledgerTransactionRepository,
            LedgerEntryRepository ledgerEntryRepository,
            AccountLockManager accountLockManager,
            IdempotencyStore idempotencyStore,
            TransactionTemplate transactionTemplate,
            OptimisticConcurrencyExecutor concurrencyExecutor,
            ApplicationEventPublisher eventPublisher
    ) {
        this.accountRepository = accountRepository;
        this.ledgerTransactionRepository = ledgerTransactionRepository;
        this.ledgerEntryRepository = ledgerEntryRepository;
        this.accountLockManager = accountLockManager;
        this.idempotencyStore = idempotencyStore;
        this.transactionTemplate = transactionTemplate;
        this.concurrencyExecutor = concurrencyExecutor;
        this.eventPublisher = eventPublisher;
    }

    public TransactionResponse execute(TransferCommand command) {
        if (Objects.equals(command.fromAccountId(), command.toAccountId())) {
            throw new InvalidAmountException("Transfer accounts must be different.");
        }

        Optional<TransactionResponse> cached = idempotencyStore.getProcessedTransfer(command.idempotencyKey());
        if (cached.isPresent()) {
            return cached.get();
        }

        Optional<TransactionResponse> persisted = ledgerTransactionRepository.findByIdempotencyKey(command.idempotencyKey())
                .map(this::toResponse);
        if (persisted.isPresent()) {
            idempotencyStore.storeProcessedTransfer(command.idempotencyKey(), persisted.get(), PROCESSED_TTL);
            return persisted.get();
        }

        if (!idempotencyStore.markProcessing(command.idempotencyKey(), PROCESSING_TTL)) {
            return idempotencyStore.getProcessedTransfer(command.idempotencyKey())
                    .orElseThrow(() -> new DuplicateRequestInFlightException(command.idempotencyKey()));
        }

        try {
            TransactionResponse response = concurrencyExecutor.execute(
                    "transfer:" + command.fromAccountId() + ":" + command.toAccountId(),
                    attempt -> {
                        AccountSnapshot snapshot = attempt == 1 ? prefetch(command) : null;

                        return accountLockManager.executeWithLocks(
                                List.of(command.fromAccountId(), command.toAccountId()),
                                () -> Objects.requireNonNull(
                                        transactionTemplate.execute(status ->
                                                process(command, attempt == 1 ? snapshot : prefetch(command))
                                        ),
                                        "Transfer transaction returned no result."
                                )
                        );
                    }
            );

            idempotencyStore.storeProcessedTransfer(command.idempotencyKey(), response, PROCESSED_TTL);
            return response;
        } finally {
            idempotencyStore.clearProcessing(command.idempotencyKey());
        }
    }

    private TransactionResponse process(TransferCommand command, AccountSnapshot snapshot) {
        LedgerTransaction transaction = LedgerTransaction.pending(
                TransactionType.TRANSFER,
                command.fromAccountId(),
                command.toAccountId(),
                command.amount(),
                command.idempotencyKey(),
                get("requestId")
        );

        try {
            snapshot.fromAccount().debit(command.amount());
            snapshot.toAccount().credit(command.amount());

            accountRepository.save(snapshot.fromAccount());
            accountRepository.save(snapshot.toAccount());

            transaction.markCompleted();
            ledgerTransactionRepository.save(transaction);
            ledgerEntryRepository.saveAll(List.of(
                    LedgerEntry.debit(transaction.id(), command.fromAccountId(), command.amount()),
                    LedgerEntry.credit(transaction.id(), command.toAccountId(), command.amount())
            ));

            eventPublisher.publishEvent(new TransactionCompletedEvent(
                    transaction.id(),
                    transaction.transactionType(),
                    transaction.fromAccountId(),
                    transaction.toAccountId(),
                    transaction.amount(),
                    transaction.status().name(),
                    transaction.idempotencyKey(),
                    transaction.createdAt(),
                    transaction.completedAt(),
                    transaction.requestId()
            ));
            log.info(
                    "Transfer completed from {} to {} amount {} transaction {}.",
                    command.fromAccountId(),
                    command.toAccountId(),
                    command.amount(),
                    transaction.id()
            );
        } catch (InsufficientFundsException exception) {
            transaction.markFailed(exception.getMessage());
            ledgerTransactionRepository.save(transaction);
            log.warn(
                    "Transfer failed from {} to {} amount {} transaction {} due to insufficient funds.",
                    command.fromAccountId(),
                    command.toAccountId(),
                    command.amount(),
                    transaction.id()
            );
        }

        return TransactionResponseMapper.toResponse(transaction);
    }

    private AccountSnapshot prefetch(TransferCommand command) {
        return new AccountSnapshot(loadAccount(command.fromAccountId()), loadAccount(command.toAccountId()));
    }

    private Account loadAccount(UUID accountId) {
        return accountRepository.findById(accountId).orElseThrow(() -> new AccountNotFoundException(accountId));
    }

    private TransactionResponse toResponse(LedgerTransaction transaction) {
        return TransactionResponseMapper.toResponse(transaction);
    }

    private record AccountSnapshot(Account fromAccount, Account toAccount) {
    }
}
