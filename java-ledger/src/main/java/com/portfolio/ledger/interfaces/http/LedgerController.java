package com.portfolio.ledger.interfaces.http;

import com.portfolio.ledger.application.dto.BalanceResponse;
import com.portfolio.ledger.application.dto.CreditCommand;
import com.portfolio.ledger.application.dto.DebitCommand;
import com.portfolio.ledger.application.dto.TransactionResponse;
import com.portfolio.ledger.application.dto.TransferCommand;
import com.portfolio.ledger.application.usecase.CreditUseCase;
import com.portfolio.ledger.application.usecase.DebitUseCase;
import com.portfolio.ledger.application.usecase.GetBalanceUseCase;
import com.portfolio.ledger.application.usecase.ListAccountsUseCase;
import com.portfolio.ledger.application.usecase.ListTransactionsUseCase;
import com.portfolio.ledger.application.usecase.TransferUseCase;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/ledger")
public class LedgerController {

    private final CreditUseCase creditUseCase;
    private final DebitUseCase debitUseCase;
    private final TransferUseCase transferUseCase;
    private final GetBalanceUseCase getBalanceUseCase;
    private final ListAccountsUseCase listAccountsUseCase;
    private final ListTransactionsUseCase listTransactionsUseCase;

    public LedgerController(
            CreditUseCase creditUseCase,
            DebitUseCase debitUseCase,
            TransferUseCase transferUseCase,
            GetBalanceUseCase getBalanceUseCase,
            ListAccountsUseCase listAccountsUseCase,
            ListTransactionsUseCase listTransactionsUseCase
    ) {
        this.creditUseCase = creditUseCase;
        this.debitUseCase = debitUseCase;
        this.transferUseCase = transferUseCase;
        this.getBalanceUseCase = getBalanceUseCase;
        this.listAccountsUseCase = listAccountsUseCase;
        this.listTransactionsUseCase = listTransactionsUseCase;
    }

    @PostMapping("/credit")
    public ResponseEntity<TransactionResponse> credit(@Valid @RequestBody CreditCommand command) {
        return ResponseEntity.ok(creditUseCase.execute(command));
    }

    @PostMapping("/debit")
    public ResponseEntity<TransactionResponse> debit(@Valid @RequestBody DebitCommand command) {
        return ResponseEntity.ok(debitUseCase.execute(command));
    }

    @PostMapping("/transfer")
    public ResponseEntity<TransactionResponse> transfer(@Valid @RequestBody TransferCommand command) {
        return ResponseEntity.ok(transferUseCase.execute(command));
    }

    @GetMapping("/balance/{accountId}")
    public ResponseEntity<BalanceResponse> balance(@PathVariable UUID accountId) {
        return ResponseEntity.ok(getBalanceUseCase.execute(accountId));
    }

    @GetMapping("/accounts")
    public ResponseEntity<List<BalanceResponse>> accounts() {
        return ResponseEntity.ok(listAccountsUseCase.execute());
    }

    @GetMapping("/transactions")
    public ResponseEntity<List<TransactionResponse>> transactions(@RequestParam(defaultValue = "20") int limit) {
        return ResponseEntity.ok(listTransactionsUseCase.execute(limit));
    }
}
