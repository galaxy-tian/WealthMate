# qwen3 Model Gateway

独立 FastAPI 网关，将 OpenAI Chat Completions 请求转换为 Ollama `/api/chat`，统一使用 `qwen3:8b`，并强制 `think=false`、保留流式输出。

## 本地启动

```powershell
Set-Location model-gateway
python -m pip install -r requirements.txt
uvicorn app.main:app --host 127.0.0.1 --port 8000
```

## Docker 启动

```powershell
docker compose build model-gateway
docker compose up -d model-gateway
```

默认映射到 `http://127.0.0.1:11435`。

## 环境变量

| 变量 | 默认值 | 说明 |
| --- | --- | --- |
| `OLLAMA_BASE_URL` | `http://host.docker.internal:11434` | Ollama 基础地址 |
| `MODEL_NAME` | `qwen3:8b` | 唯一公开模型 |
| `MODEL_KEEP_ALIVE` | `-1` | Ollama keep alive，默认永久常驻 |
| `MODEL_DEFAULT_TEMPERATURE` | `0.2` | 默认温度 |
| `MODEL_MAX_OUTPUT_TOKENS` | `2048` | 输出上限 |
| `MODEL_GATEWAY_LOG_LEVEL` | `INFO` | 日志级别 |
| `MODEL_GATEWAY_API_KEY` | 空 | 非空时启用 Bearer 认证 |
| `MODEL_GATEWAY_WARMUP_ENABLED` | `true` | 启动后台常驻监测与自动恢复 |

`/health` 通过 `/api/tags` 检查 Ollama 能否连接及配置的模型是否可用。`/ready` 通过 `/api/ps` 检查模型是否已载入，未载入时返回 503。

## curl 测试

```powershell
curl http://127.0.0.1:11435/health
curl http://127.0.0.1:11435/v1/models
curl http://127.0.0.1:11435/v1/chat/completions `
  -H "Content-Type: application/json" `
  -d "{\"model\":\"qwen3:8b\",\"stream\":true,\"messages\":[{\"role\":\"user\",\"content\":\"仅回复 OK\"}]}"
```

## Dify 后续基础地址

```text
http://host.docker.internal:11435/v1
```

本阶段不要切换 Dify 或现有智能投顾调用链。

## 安全注意事项

生产或共享环境应设置 `MODEL_GATEWAY_API_KEY`。常驻监测日志只输出 `event`、`model`、`durationMs`、`loaded`、`ollamaReachable`、`retryCount` 和 `errorType`，不记录消息正文、Authorization、API Key、客户数据、持仓数据、Ollama 原始响应或思考内容。

## 性能测试

```powershell
python .\model-gateway\scripts\benchmark.py
```
