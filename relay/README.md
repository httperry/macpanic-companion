# MacPanic Relay Server

Lightweight HTTP-to-WebSocket broadcast server. Your Android app sends an authenticated `POST /trigger` request, and this server immediately forwards the command over WebSocket (`/ws`) to your connected Mac.

## Endpoints

- `GET /health` — Health check returning `{ status, connectedAgents, serverTime }`.
- `POST /trigger` — Authenticated via `Authorization: Bearer <AUTH_TOKEN>`.
  - Body: `{ "action": "kill" | "hide", "timestamp": 1700000000000, "id": "uuid" }`
- `WS /ws` (or `/`) — Authenticated via `Authorization: Bearer <AUTH_TOKEN>` header or `?token=<AUTH_TOKEN>`.

## Environment Variables

| Variable | Default | Description |
| --- | --- | --- |
| `PORT` | `8080` | HTTP/WS listening port |
| `AUTH_TOKEN` | *(empty)* | Shared secret required for both `/trigger` and `/ws` |

## Local Run

```bash
npm install
AUTH_TOKEN="your-long-random-secret" npm start
```

## Free Hosting Notes

Deploy this folder directly to Render, Fly.io, Railway, or any Node/Docker host with `AUTH_TOKEN` configured as an environment variable. Use `https://` in the Android app and `wss://` in the Mac agent.
