using System.Text.Json;
using dotnet_audit.Contracts;
using Microsoft.Extensions.Options;
using StackExchange.Redis;

namespace dotnet_audit.Services;

public sealed class RedisAuditSubscriberWorker : BackgroundService
{
    private readonly IConnectionMultiplexer _connectionMultiplexer;
    private readonly IMerkleTreeService _merkleTreeService;
    private readonly AuditSettings _settings;
    private readonly ILogger<RedisAuditSubscriberWorker> _logger;

    public RedisAuditSubscriberWorker(
        IConnectionMultiplexer connectionMultiplexer,
        IMerkleTreeService merkleTreeService,
        IOptions<AuditSettings> settings,
        ILogger<RedisAuditSubscriberWorker> logger)
    {
        _connectionMultiplexer = connectionMultiplexer;
        _merkleTreeService = merkleTreeService;
        _settings = settings.Value;
        _logger = logger;
    }

    protected override async Task ExecuteAsync(CancellationToken stoppingToken)
    {
        var subscriber = _connectionMultiplexer.GetSubscriber();
        var channel = RedisChannel.Literal(_settings.RedisChannel);
        var queue = await subscriber.SubscribeAsync(channel);

        _logger.LogInformation("Subscribed to Redis channel {Channel}.", _settings.RedisChannel);

        queue.OnMessage(async message =>
        {
            try
            {
                var payload = message.Message.ToString();
                var transaction = JsonSerializer.Deserialize<AuditTransactionMessage>(payload);
                if (transaction is null)
                {
                    return;
                }

                await _merkleTreeService.EnqueueAsync(transaction, stoppingToken);
            }
            catch (Exception exception)
            {
                _logger.LogError(exception, "Failed to process Redis audit message.");
            }
        });

        try
        {
            using var timer = new PeriodicTimer(TimeSpan.FromSeconds(_settings.FlushIntervalSeconds));
            while (await timer.WaitForNextTickAsync(stoppingToken))
            {
                await _merkleTreeService.FlushPendingAsync(stoppingToken);
            }
        }
        catch (OperationCanceledException)
        {
            _logger.LogInformation("Audit worker cancellation requested.");
        }
        finally
        {
            await subscriber.UnsubscribeAsync(channel);
            await _merkleTreeService.FlushPendingAsync(CancellationToken.None);
        }
    }
}
