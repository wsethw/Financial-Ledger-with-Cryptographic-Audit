using System.ComponentModel.DataAnnotations;

namespace dotnet_audit.Contracts;

public sealed class AuditSettings
{
    [Required]
    public string RedisChannel { get; init; } = "ledger:transaction:completed";

    [Range(1, 3600)]
    public int FlushIntervalSeconds { get; init; } = 60;

    [Range(1, 5000)]
    public int BlockSize { get; init; } = 100;
}
