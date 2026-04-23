using System.Data;
using dotnet_audit.Contracts;
using Dapper;
using Npgsql;

namespace dotnet_audit.Infrastructure;

public interface IAuditRepository
{
    Task<long> SaveBlockAsync(PersistedMerkleBlock block, CancellationToken cancellationToken);
    Task<StoredMerkleBlock?> GetBlockAsync(long blockId, CancellationToken cancellationToken);
    Task<IReadOnlyList<AuditBlockSummaryResponse>> GetRecentBlocksAsync(int limit, CancellationToken cancellationToken);
}

public sealed class AuditRepository : IAuditRepository
{
    private readonly string _connectionString;

    public AuditRepository(IConfiguration configuration)
    {
        _connectionString = configuration.GetConnectionString("Postgres")
                            ?? throw new InvalidOperationException("Postgres connection string is required.");
    }

    public async Task<long> SaveBlockAsync(PersistedMerkleBlock block, CancellationToken cancellationToken)
    {
        await using var connection = new NpgsqlConnection(_connectionString);
        await connection.OpenAsync(cancellationToken);
        await using var transaction = await connection.BeginTransactionAsync(cancellationToken);

        var blockId = await connection.ExecuteScalarAsync<long>(new CommandDefinition(
            @"INSERT INTO ledger.merkle_audit (transaction_count, node_count, merkle_root, hash_algorithm, started_at, closed_at)
              VALUES (@TransactionCount, @NodeCount, @MerkleRoot, @HashAlgorithm, @StartedAt, @ClosedAt)
              RETURNING block_id;",
            new
            {
                block.TransactionCount,
                block.NodeCount,
                block.MerkleRoot,
                block.HashAlgorithm,
                block.StartedAt,
                block.ClosedAt
            },
            transaction,
            cancellationToken: cancellationToken));

        const string sql = """
            INSERT INTO ledger.merkle_nodes (
                block_id,
                level,
                node_index,
                hash,
                left_hash,
                right_hash,
                transaction_id,
                payload_json,
                is_leaf
            )
            VALUES (
                @BlockId,
                @Level,
                @NodeIndex,
                @Hash,
                @LeftHash,
                @RightHash,
                @TransactionId,
                CAST(@PayloadJson AS jsonb),
                @IsLeaf
            );
            """;

        foreach (var node in block.Nodes)
        {
            await connection.ExecuteAsync(new CommandDefinition(
                sql,
                new
                {
                    BlockId = blockId,
                    node.Level,
                    node.NodeIndex,
                    node.Hash,
                    node.LeftHash,
                    node.RightHash,
                    node.TransactionId,
                    node.PayloadJson,
                    node.IsLeaf
                },
                transaction,
                cancellationToken: cancellationToken));
        }

        await transaction.CommitAsync(cancellationToken);
        return blockId;
    }

    public async Task<StoredMerkleBlock?> GetBlockAsync(long blockId, CancellationToken cancellationToken)
    {
        await using var connection = new NpgsqlConnection(_connectionString);
        await connection.OpenAsync(cancellationToken);

        var block = await connection.QuerySingleOrDefaultAsync<StoredMerkleBlockHeader>(new CommandDefinition(
            @"SELECT block_id AS BlockId,
                     node_count AS NodeCount,
                     transaction_count AS TransactionCount,
                     merkle_root AS MerkleRoot,
                     hash_algorithm AS HashAlgorithm,
                     started_at AS StartedAt,
                     closed_at AS ClosedAt,
                     created_at AS CreatedAt
              FROM ledger.merkle_audit
              WHERE block_id = @BlockId;",
            new { BlockId = blockId },
            cancellationToken: cancellationToken));

        if (block is null)
        {
            return null;
        }

        var nodes = (await connection.QueryAsync<StoredMerkleNode>(new CommandDefinition(
            @"SELECT block_id AS BlockId,
                     level AS Level,
                     node_index AS NodeIndex,
                     hash AS Hash,
                     left_hash AS LeftHash,
                     right_hash AS RightHash,
                     transaction_id AS TransactionId,
                     payload_json::text AS PayloadJson,
                     is_leaf AS IsLeaf
              FROM ledger.merkle_nodes
              WHERE block_id = @BlockId
              ORDER BY level, node_index;",
            new { BlockId = blockId },
            cancellationToken: cancellationToken))).ToList();

        return new StoredMerkleBlock(block.BlockId, block.TransactionCount, block.NodeCount, block.MerkleRoot, block.HashAlgorithm, block.StartedAt, block.ClosedAt, block.CreatedAt, nodes);
    }

    public async Task<IReadOnlyList<AuditBlockSummaryResponse>> GetRecentBlocksAsync(int limit, CancellationToken cancellationToken)
    {
        await using var connection = new NpgsqlConnection(_connectionString);
        await connection.OpenAsync(cancellationToken);

        var rows = await connection.QueryAsync<AuditBlockSummaryResponse>(new CommandDefinition(
            @"SELECT block_id AS BlockId,
                     transaction_count AS TransactionCount,
                     node_count AS NodeCount,
                     merkle_root AS MerkleRoot,
                     hash_algorithm AS HashAlgorithm,
                     started_at AS StartedAt,
                     closed_at AS ClosedAt,
                     created_at AS CreatedAt
              FROM ledger.merkle_audit
              ORDER BY block_id DESC
              LIMIT @Limit;",
            new { Limit = limit },
            cancellationToken: cancellationToken));

        return rows.AsList();
    }
}

public sealed record PersistedMerkleBlock(
    string MerkleRoot,
    int TransactionCount,
    int NodeCount,
    string HashAlgorithm,
    DateTimeOffset StartedAt,
    DateTimeOffset ClosedAt,
    IReadOnlyList<PersistedMerkleNode> Nodes
);

public sealed record PersistedMerkleNode(
    int Level,
    int NodeIndex,
    string Hash,
    string? LeftHash,
    string? RightHash,
    Guid? TransactionId,
    string? PayloadJson,
    bool IsLeaf
);

file sealed record StoredMerkleBlockHeader(
    long BlockId,
    int TransactionCount,
    int NodeCount,
    string MerkleRoot,
    string HashAlgorithm,
    DateTimeOffset StartedAt,
    DateTimeOffset ClosedAt,
    DateTimeOffset CreatedAt
);

public sealed record StoredMerkleBlock(
    long BlockId,
    int TransactionCount,
    int NodeCount,
    string MerkleRoot,
    string HashAlgorithm,
    DateTimeOffset StartedAt,
    DateTimeOffset ClosedAt,
    DateTimeOffset CreatedAt,
    IReadOnlyList<StoredMerkleNode> Nodes
);

public sealed record StoredMerkleNode(
    long BlockId,
    int Level,
    int NodeIndex,
    string Hash,
    string? LeftHash,
    string? RightHash,
    Guid? TransactionId,
    string? PayloadJson,
    bool IsLeaf
);
