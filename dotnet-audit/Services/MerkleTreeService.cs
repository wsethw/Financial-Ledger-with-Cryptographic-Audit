using System.Collections.Concurrent;
using dotnet_audit.Contracts;
using dotnet_audit.Infrastructure;
using Microsoft.Extensions.Options;

namespace dotnet_audit.Services;

public interface IMerkleTreeService
{
    Task EnqueueAsync(AuditTransactionMessage message, CancellationToken cancellationToken);
    Task FlushPendingAsync(CancellationToken cancellationToken);
    Task<AuditVerificationResponse> VerifyBlockAsync(long blockId, CancellationToken cancellationToken);
    Task<IReadOnlyList<AuditBlockSummaryResponse>> GetRecentBlocksAsync(int limit, CancellationToken cancellationToken);
}

public sealed class MerkleTreeService : IMerkleTreeService
{
    private readonly ConcurrentQueue<AuditTransactionMessage> _buffer = new();
    private readonly SemaphoreSlim _flushGate = new(1, 1);
    private readonly IAuditRepository _auditRepository;
    private readonly IMerkleBlockBuilder _merkleBlockBuilder;
    private readonly ILogger<MerkleTreeService> _logger;
    private readonly AuditSettings _settings;
    private int _bufferedItemCount;

    public MerkleTreeService(
        IAuditRepository auditRepository,
        IMerkleBlockBuilder merkleBlockBuilder,
        IOptions<AuditSettings> settings,
        ILogger<MerkleTreeService> logger)
    {
        _auditRepository = auditRepository;
        _merkleBlockBuilder = merkleBlockBuilder;
        _logger = logger;
        _settings = settings.Value;
    }

    public async Task EnqueueAsync(AuditTransactionMessage message, CancellationToken cancellationToken)
    {
        _buffer.Enqueue(message);
        var pendingCount = Interlocked.Increment(ref _bufferedItemCount);

        if (pendingCount >= _settings.BlockSize)
        {
            await FlushCoreAsync(forcePartial: false, cancellationToken);
        }
    }

    public Task FlushPendingAsync(CancellationToken cancellationToken) => FlushCoreAsync(forcePartial: true, cancellationToken);

    public async Task<AuditVerificationResponse> VerifyBlockAsync(long blockId, CancellationToken cancellationToken)
    {
        var block = await _auditRepository.GetBlockAsync(blockId, cancellationToken);
        if (block is null)
        {
            return new AuditVerificationResponse(blockId, "BLOCK_NOT_FOUND", null, null, 0, 0, null);
        }

        var leaves = block.Nodes
            .Where(node => node.IsLeaf)
            .OrderBy(node => node.NodeIndex)
            .Select(node =>
            {
                if (string.IsNullOrWhiteSpace(node.PayloadJson))
                {
                    throw new InvalidOperationException($"Leaf node {node.NodeIndex} from block {blockId} has no payload.");
                }

                return System.Text.Json.JsonSerializer.Deserialize<AuditTransactionMessage>(node.PayloadJson, JsonOptions())
                       ?? throw new InvalidOperationException($"Invalid payload for leaf node {node.NodeIndex} from block {blockId}.");
            })
            .ToList();

        var recalculated = _merkleBlockBuilder.Build(leaves);
        var storedNodes = block.Nodes.ToDictionary(node => (node.Level, node.NodeIndex));
        var mismatchCount = recalculated.Nodes.Count(node =>
            !storedNodes.TryGetValue((node.Level, node.NodeIndex), out var storedNode) ||
            !string.Equals(storedNode.Hash, node.Hash, StringComparison.OrdinalIgnoreCase) ||
            !string.Equals(storedNode.LeftHash, node.LeftHash, StringComparison.OrdinalIgnoreCase) ||
            !string.Equals(storedNode.RightHash, node.RightHash, StringComparison.OrdinalIgnoreCase));

        var status = mismatchCount == 0 &&
                     string.Equals(block.MerkleRoot, recalculated.MerkleRoot, StringComparison.OrdinalIgnoreCase)
            ? "VERIFIED"
            : "INTEGRITY_VIOLATION";

        return new AuditVerificationResponse(
            blockId,
            status,
            block.MerkleRoot,
            recalculated.MerkleRoot,
            block.TransactionCount,
            mismatchCount,
            block.HashAlgorithm);
    }

    public Task<IReadOnlyList<AuditBlockSummaryResponse>> GetRecentBlocksAsync(int limit, CancellationToken cancellationToken)
    {
        var normalizedLimit = Math.Clamp(limit, 1, 50);
        return _auditRepository.GetRecentBlocksAsync(normalizedLimit, cancellationToken);
    }

    private async Task FlushCoreAsync(bool forcePartial, CancellationToken cancellationToken)
    {
        await _flushGate.WaitAsync(cancellationToken);
        try
        {
            while ((Volatile.Read(ref _bufferedItemCount) >= _settings.BlockSize) || (forcePartial && !_buffer.IsEmpty))
            {
                var targetSize = forcePartial
                    ? Math.Min(_settings.BlockSize, Math.Max(Volatile.Read(ref _bufferedItemCount), 0))
                    : _settings.BlockSize;
                var batch = new List<AuditTransactionMessage>(targetSize);

                while (batch.Count < targetSize && _buffer.TryDequeue(out var item))
                {
                    batch.Add(item);
                    Interlocked.Decrement(ref _bufferedItemCount);
                }

                if (batch.Count == 0)
                {
                    break;
                }

                var block = _merkleBlockBuilder.Build(batch);
                var blockId = await _auditRepository.SaveBlockAsync(block, cancellationToken);

                _logger.LogInformation(
                    "Merkle block {BlockId} persisted with {TransactionCount} transactions, {NodeCount} nodes and root {MerkleRoot}.",
                    blockId,
                    block.TransactionCount,
                    block.NodeCount,
                    block.MerkleRoot);
            }
        }
        finally
        {
            _flushGate.Release();
        }
    }

    private static System.Text.Json.JsonSerializerOptions JsonOptions() => new()
    {
        PropertyNamingPolicy = System.Text.Json.JsonNamingPolicy.CamelCase,
        DefaultIgnoreCondition = System.Text.Json.Serialization.JsonIgnoreCondition.WhenWritingNull
    };
}
