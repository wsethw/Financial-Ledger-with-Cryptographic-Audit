using Microsoft.Extensions.Caching.StackExchangeRedis;
using StackExchange.Redis;

namespace dotnet_audit.Extensions;

public static class RedisServiceCollectionExtensions
{
    public static IServiceCollection AddStackExchangeRedis(this IServiceCollection services, IConfiguration configuration)
    {
        var redisConnection = configuration.GetConnectionString("Redis")
                             ?? throw new InvalidOperationException("Redis connection string is required.");

        services.AddSingleton<IConnectionMultiplexer>(_ =>
        {
            var options = ConfigurationOptions.Parse(redisConnection, true);
            options.AbortOnConnectFail = false;
            return ConnectionMultiplexer.Connect(options);
        });

        services.AddStackExchangeRedisCache((RedisCacheOptions options) =>
        {
            options.Configuration = redisConnection;
        });

        return services;
    }
}
