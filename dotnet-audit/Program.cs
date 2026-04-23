using System.Text.Json;
using System.Text.Json.Serialization;
using dotnet_audit.Contracts;
using dotnet_audit.Extensions;
using dotnet_audit.Infrastructure;
using dotnet_audit.Services;

var builder = WebApplication.CreateBuilder(args);

builder.Services.AddOptions<AuditSettings>()
    .Bind(builder.Configuration.GetSection("Audit"))
    .ValidateDataAnnotations()
    .Validate(settings => !string.IsNullOrWhiteSpace(settings.RedisChannel), "Redis channel is required.")
    .ValidateOnStart();

builder.Services.ConfigureHttpJsonOptions(options =>
{
    options.SerializerOptions.PropertyNamingPolicy = JsonNamingPolicy.CamelCase;
    options.SerializerOptions.DefaultIgnoreCondition = JsonIgnoreCondition.WhenWritingNull;
    options.SerializerOptions.Converters.Add(new JsonStringEnumConverter());
});

builder.Services.AddHealthChecks()
    .AddNpgSql(builder.Configuration.GetConnectionString("Postgres")!)
    .AddRedis(builder.Configuration.GetConnectionString("Redis")!);

builder.Services.AddStackExchangeRedis(builder.Configuration);
builder.Services.AddSingleton<IAuditRepository, AuditRepository>();
builder.Services.AddSingleton<IMerkleBlockBuilder, MerkleBlockBuilder>();
builder.Services.AddSingleton<IMerkleTreeService, MerkleTreeService>();
builder.Services.AddHostedService<RedisAuditSubscriberWorker>();

var app = builder.Build();

app.Use(async (context, next) =>
{
    var requestId = context.Request.Headers["X-Request-Id"].FirstOrDefault();
    if (string.IsNullOrWhiteSpace(requestId))
    {
        requestId = Guid.NewGuid().ToString();
    }

    context.Response.Headers["X-Request-Id"] = requestId;
    await next();
});

app.MapGet("/api/audit/verify/{blockId:long}", async (long blockId, IMerkleTreeService merkleTreeService, CancellationToken cancellationToken) =>
{
    var result = await merkleTreeService.VerifyBlockAsync(blockId, cancellationToken);

    return result.Status switch
    {
        "BLOCK_NOT_FOUND" => Results.NotFound(result),
        "VERIFIED" => Results.Ok(result),
        _ => Results.Conflict(result)
    };
});

app.MapGet("/api/audit/blocks", async (int? limit, IMerkleTreeService merkleTreeService, CancellationToken cancellationToken) =>
{
    var blocks = await merkleTreeService.GetRecentBlocksAsync(limit ?? 10, cancellationToken);
    return Results.Ok(blocks);
});

app.MapHealthChecks("/health");

app.Run();
