namespace dotnet_audit.Contracts;

public sealed record AuditBlockSummaryResponse(
    long BlockId,
    int TransactionCount,
    int NodeCount,
    string MerkleRoot,
    string HashAlgorithm,
    DateTimeOffset StartedAt,
    DateTimeOffset ClosedAt,
    DateTimeOffset CreatedAt
);
