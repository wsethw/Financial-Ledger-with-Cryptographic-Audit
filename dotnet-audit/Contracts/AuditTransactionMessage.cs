using System.Text.Json.Serialization;

namespace dotnet_audit.Contracts;

public sealed record AuditTransactionMessage(
    [property: JsonPropertyName("transactionId")] Guid TransactionId,
    [property: JsonPropertyName("transactionType")] string TransactionType,
    [property: JsonPropertyName("fromAccountId")] Guid? FromAccountId,
    [property: JsonPropertyName("toAccountId")] Guid? ToAccountId,
    [property: JsonPropertyName("amount")] decimal Amount,
    [property: JsonPropertyName("status")] string Status,
    [property: JsonPropertyName("idempotencyKey")] string? IdempotencyKey,
    [property: JsonPropertyName("createdAt")] DateTimeOffset CreatedAt,
    [property: JsonPropertyName("completedAt")] DateTimeOffset CompletedAt,
    [property: JsonPropertyName("requestId")] string? RequestId
);
