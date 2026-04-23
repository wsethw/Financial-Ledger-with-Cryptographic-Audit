using dotnet_audit.Contracts;
using dotnet_audit.Services;
using Xunit;

namespace dotnet_audit.Tests;

public sealed class MerkleBlockBuilderTests
{
    private readonly MerkleBlockBuilder _builder = new();

    [Fact]
    public void Build_ShouldCreateDeterministicRoot_ForIdenticalInput()
    {
        var batch = new[]
        {
            Message("aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa", "TRANSFER", "11111111-1111-1111-1111-111111111111", "22222222-2222-2222-2222-222222222222", 10.5000m, "REQ-001"),
            Message("bbbbbbbb-bbbb-bbbb-bbbb-bbbbbbbbbbbb", "DEBIT", "11111111-1111-1111-1111-111111111111", null, 5.0000m, "REQ-002")
        };

        var first = _builder.Build(batch);
        var second = _builder.Build(batch);

        Assert.Equal(first.MerkleRoot, second.MerkleRoot);
        Assert.Equal("SHA-256", first.HashAlgorithm);
        Assert.Equal(3, first.NodeCount);
    }

    [Fact]
    public void Build_ShouldChangeRoot_WhenAnyLeafChanges()
    {
        var original = new[]
        {
            Message("aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa", "TRANSFER", "11111111-1111-1111-1111-111111111111", "22222222-2222-2222-2222-222222222222", 10.5000m, "REQ-001"),
            Message("bbbbbbbb-bbbb-bbbb-bbbb-bbbbbbbbbbbb", "DEBIT", "11111111-1111-1111-1111-111111111111", null, 5.0000m, "REQ-002")
        };

        var tampered = new[]
        {
            Message("aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa", "TRANSFER", "11111111-1111-1111-1111-111111111111", "22222222-2222-2222-2222-222222222222", 10.5001m, "REQ-001"),
            Message("bbbbbbbb-bbbb-bbbb-bbbb-bbbbbbbbbbbb", "DEBIT", "11111111-1111-1111-1111-111111111111", null, 5.0000m, "REQ-002")
        };

        var originalBlock = _builder.Build(original);
        var tamperedBlock = _builder.Build(tampered);

        Assert.NotEqual(originalBlock.MerkleRoot, tamperedBlock.MerkleRoot);
    }

    private static AuditTransactionMessage Message(
        string transactionId,
        string transactionType,
        string? fromAccountId,
        string? toAccountId,
        decimal amount,
        string requestId)
    {
        return new AuditTransactionMessage(
            Guid.Parse(transactionId),
            transactionType,
            fromAccountId is null ? null : Guid.Parse(fromAccountId),
            toAccountId is null ? null : Guid.Parse(toAccountId),
            amount,
            "COMPLETED",
            $"idem-{requestId}",
            DateTimeOffset.Parse("2026-04-22T12:00:00Z"),
            DateTimeOffset.Parse("2026-04-22T12:00:01Z"),
            requestId
        );
    }
}
