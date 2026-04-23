package com.portfolio.ledger.application.usecase;

import com.portfolio.ledger.application.dto.TransactionResponse;
import com.portfolio.ledger.application.dto.TransferCommand;
import com.portfolio.ledger.application.ports.AccountLockManager;
import com.portfolio.ledger.application.ports.AccountRepository;
import com.portfolio.ledger.application.ports.IdempotencyStore;
import com.portfolio.ledger.application.ports.LedgerEntryRepository;
import com.portfolio.ledger.application.ports.LedgerTransactionRepository;
import com.portfolio.ledger.domain.account.Account;
import com.portfolio.ledger.domain.entry.LedgerEntry;
import com.portfolio.ledger.domain.event.TransactionCompletedEvent;
import com.portfolio.ledger.domain.transaction.LedgerTransaction;
import com.portfolio.ledger.domain.transaction.TransactionStatus;
import com.portfolio.ledger.domain.transaction.TransactionType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.util.Collection;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TransferUseCaseTest {

    @Mock
    private AccountRepository accountRepository;
    @Mock
    private LedgerTransactionRepository ledgerTransactionRepository;
    @Mock
    private LedgerEntryRepository ledgerEntryRepository;
    @Mock
    private AccountLockManager accountLockManager;
    @Mock
    private IdempotencyStore idempotencyStore;
    @Mock
    private TransactionTemplate transactionTemplate;
    @Mock
    private OptimisticConcurrencyExecutor concurrencyExecutor;
    @Mock
    private ApplicationEventPublisher eventPublisher;

    private TransferUseCase transferUseCase;

    @BeforeEach
    void setUp() {
        transferUseCase = new TransferUseCase(
                accountRepository,
                ledgerTransactionRepository,
                ledgerEntryRepository,
                accountLockManager,
                idempotencyStore,
                transactionTemplate,
                concurrencyExecutor,
                eventPublisher
        );
    }

    @Test
    void executeShouldReturnCachedResponseWhenTransferWasAlreadyProcessed() {
        TransferCommand command = new TransferCommand(
                UUID.randomUUID(),
                UUID.randomUUID(),
                new BigDecimal("10.0000"),
                "idem-12345678"
        );
        TransactionResponse cached = new TransactionResponse(
                UUID.randomUUID(),
                TransactionType.TRANSFER,
                command.fromAccountId(),
                command.toAccountId(),
                command.amount(),
                TransactionStatus.COMPLETED,
                command.idempotencyKey(),
                Instant.parse("2026-04-22T15:00:00Z"),
                Instant.parse("2026-04-22T15:00:01Z"),
                null,
                "req-1"
        );

        when(idempotencyStore.getProcessedTransfer(command.idempotencyKey())).thenReturn(Optional.of(cached));

        TransactionResponse result = transferUseCase.execute(command);

        assertSame(cached, result);
        verify(ledgerTransactionRepository, never()).save(any());
        verify(accountLockManager, never()).executeWithLocks(anyCollection(), any());
    }

    @Test
    void executeShouldPersistDoubleEntryAndPublishAuditEventOnSuccessfulTransfer() {
        UUID fromAccountId = UUID.randomUUID();
        UUID toAccountId = UUID.randomUUID();
        TransferCommand command = new TransferCommand(fromAccountId, toAccountId, new BigDecimal("25.5000"), "idem-success-001");
        Account source = new Account(fromAccountId, new BigDecimal("100.0000"), 0L);
        Account destination = new Account(toAccountId, new BigDecimal("10.0000"), 0L);

        when(idempotencyStore.getProcessedTransfer(command.idempotencyKey())).thenReturn(Optional.empty());
        when(ledgerTransactionRepository.findByIdempotencyKey(command.idempotencyKey())).thenReturn(Optional.empty());
        when(idempotencyStore.markProcessing(command.idempotencyKey(), Duration.ofMinutes(5))).thenReturn(true);
        when(accountRepository.findById(fromAccountId)).thenReturn(Optional.of(source));
        when(accountRepository.findById(toAccountId)).thenReturn(Optional.of(destination));
        when(accountRepository.save(any(Account.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(ledgerTransactionRepository.save(any(LedgerTransaction.class))).thenAnswer(invocation -> invocation.getArgument(0));

        doAnswer(invocation -> ((Supplier<?>) invocation.getArgument(1)).get())
                .when(accountLockManager)
                .executeWithLocks(anyCollection(), any());
        when(transactionTemplate.execute(any())).thenAnswer(invocation -> invocation.<org.springframework.transaction.support.TransactionCallback<TransactionResponse>>getArgument(0).doInTransaction(null));
        when(concurrencyExecutor.execute(anyString(), any())).thenAnswer(invocation ->
                invocation.<OptimisticConcurrencyExecutor.AttemptAwareAction<TransactionResponse>>getArgument(1).execute(1)
        );

        TransactionResponse result = transferUseCase.execute(command);

        assertEquals(TransactionStatus.COMPLETED, result.status());
        assertEquals(TransactionType.TRANSFER, result.transactionType());
        assertEquals(new BigDecimal("74.5000"), source.balance());
        assertEquals(new BigDecimal("35.5000"), destination.balance());

        verify(ledgerEntryRepository).saveAll(org.mockito.ArgumentMatchers.<Collection<LedgerEntry>>argThat(entries -> entries.size() == 2));

        ArgumentCaptor<TransactionCompletedEvent> eventCaptor = ArgumentCaptor.forClass(TransactionCompletedEvent.class);
        verify(eventPublisher).publishEvent(eventCaptor.capture());
        assertEquals(TransactionType.TRANSFER, eventCaptor.getValue().transactionType());
        assertEquals(fromAccountId, eventCaptor.getValue().fromAccountId());
        assertEquals(toAccountId, eventCaptor.getValue().toAccountId());
        assertTrue(eventCaptor.getValue().completedAt() != null);

        verify(idempotencyStore).storeProcessedTransfer(anyString(), any(TransactionResponse.class), any(Duration.class));
        verify(idempotencyStore).clearProcessing(command.idempotencyKey());
    }
}
