namespace dotnet_audit.Contracts;

public sealed record AuditVerificationResponse(
    long BlockId,
    string Status,
    string? StoredRoot,
    string? RecalculatedRoot,
    int TransactionCount,
    int NodeMismatchCount,
    string? HashAlgorithm
);
