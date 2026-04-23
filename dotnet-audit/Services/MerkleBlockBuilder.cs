using System.Globalization;
using System.Security.Cryptography;
using System.Text;
using System.Text.Json;
using System.Text.Json.Serialization;
using dotnet_audit.Contracts;
using dotnet_audit.Infrastructure;

namespace dotnet_audit.Services;

public interface IMerkleBlockBuilder
{
    PersistedMerkleBlock Build(IReadOnlyList<AuditTransactionMessage> batch);
}

public sealed class MerkleBlockBuilder : IMerkleBlockBuilder
{
    public const string HashAlgorithmName = "SHA-256";

    public PersistedMerkleBlock Build(IReadOnlyList<AuditTransactionMessage> batch)
    {
        if (batch.Count == 0)
        {
            throw new InvalidOperationException("Cannot build a Merkle block with zero transactions.");
        }

        var startedAt = batch.Min(message => message.CreatedAt);
        var closedAt = DateTimeOffset.UtcNow;
        var allNodes = new List<PersistedMerkleNode>(batch.Count * 2);
        var currentLevel = batch.Select((message, index) =>
        {
            var payloadJson = JsonSerializer.Serialize(message, JsonOptions());
            var leafPayload = new MerkleLeafPayload(
                TransactionId: message.TransactionId.ToString("N"),
                TransactionType: message.TransactionType,
                FromAccountId: message.FromAccountId?.ToString("N"),
                ToAccountId: message.ToAccountId?.ToString("N"),
                Amount: message.Amount.ToString("0.0000", CultureInfo.InvariantCulture),
                Status: message.Status,
                IdempotencyKey: message.IdempotencyKey,
                CreatedAt: message.CreatedAt.UtcDateTime.ToString("O", CultureInfo.InvariantCulture),
                CompletedAt: message.CompletedAt.UtcDateTime.ToString("O", CultureInfo.InvariantCulture),
                RequestId: message.RequestId
            );

            var hash = Sha256Hex(JsonSerializer.Serialize(leafPayload, JsonOptions()));
            var node = new PersistedMerkleNode(
                Level: 0,
                NodeIndex: index,
                Hash: hash,
                LeftHash: null,
                RightHash: null,
                TransactionId: message.TransactionId,
                PayloadJson: payloadJson,
                IsLeaf: true);

            allNodes.Add(node);
            return node;
        }).ToList();

        var level = 1;
        while (currentLevel.Count > 1)
        {
            var parentLevel = new List<PersistedMerkleNode>();

            for (var i = 0; i < currentLevel.Count; i += 2)
            {
                var left = currentLevel[i];
                var right = i + 1 < currentLevel.Count ? currentLevel[i + 1] : currentLevel[i];
                var parentHash = Sha256Hex(left.Hash + right.Hash);
                var parentNode = new PersistedMerkleNode(
                    Level: level,
                    NodeIndex: i / 2,
                    Hash: parentHash,
                    LeftHash: left.Hash,
                    RightHash: right.Hash,
                    TransactionId: null,
                    PayloadJson: null,
                    IsLeaf: false);

                allNodes.Add(parentNode);
                parentLevel.Add(parentNode);
            }

            currentLevel = parentLevel;
            level++;
        }

        return new PersistedMerkleBlock(
            MerkleRoot: currentLevel[0].Hash,
            TransactionCount: batch.Count,
            NodeCount: allNodes.Count,
            HashAlgorithm: HashAlgorithmName,
            StartedAt: startedAt,
            ClosedAt: closedAt,
            Nodes: allNodes);
    }

    private static string Sha256Hex(string content)
    {
        var bytes = SHA256.HashData(Encoding.UTF8.GetBytes(content));
        return Convert.ToHexString(bytes).ToLowerInvariant();
    }

    private static JsonSerializerOptions JsonOptions() => new()
    {
        DefaultIgnoreCondition = JsonIgnoreCondition.WhenWritingNull,
        PropertyNamingPolicy = JsonNamingPolicy.CamelCase
    };

    private sealed record MerkleLeafPayload(
        string TransactionId,
        string TransactionType,
        string? FromAccountId,
        string? ToAccountId,
        string Amount,
        string Status,
        string? IdempotencyKey,
        string CreatedAt,
        string CompletedAt,
        string? RequestId
    );
}
