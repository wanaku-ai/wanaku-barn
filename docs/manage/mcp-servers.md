---
title: MCP server collection
description: Keep a collection of MCP servers in Barn with the admin UI or the REST API, and add a server from the collection to the Wanaku router as a forward.
---

# Manage a collection of MCP servers

Barn can store the MCP servers that you use with Wanaku. You can then add a server from the collection to the router. The router exposes the tools, resources, and prompts of that server.

## Prerequisites

- A running Barn backend. The examples use `http://localhost:8180`.
- To add servers to the router: a running Wanaku router that Barn can connect to.

## Connect Barn to the router

Set the URL of the router management API. Without this URL, you can manage the collection, but you cannot add servers to the router.

```properties
wanaku.router.url=http://localhost:8080
```

If a proxy in front of the router requires a bearer token, also set `wanaku.router.token`. Use the `WANAKU_ROUTER_TOKEN` environment variable to keep the token out of files. See [Wanaku configuration](../reference/configuration.md#1-barn-backend).

The Wanaku Operator does not set the router URL. In a cluster, add it to `spec.barn.env` of the `WanakuRouter` resource. Replace `<router>` with the name of that resource:

```yaml
spec:
  barn:
    env:
      - name: WANAKU_ROUTER_URL
        value: http://server-<router>:8080
```

> [!WARNING]
> Each client that can use the Barn API can add servers to the router with this token. Restrict access to Barn. See [Secure a deployment](../operate/secure-a-deployment.md).

## Use the MCP Servers page

The admin UI shows the collection on the **MCP Servers** page.

1. Open **MCP Servers**.
2. Select **Add MCP server**.
3. Enter the name and the URL. The description and the namespace are optional.
4. Select **Save**.
5. In the row of the server, select the first button, for example **Add weather to the router**.

The page then shows how many tools, resources, and prompts the router discovered. If the router cannot reach the MCP server, the page shows a warning with the reason. The router keeps the forward.

Each row also has buttons to edit and remove the server. These actions do not change the router. See [Change or remove a server](#change-or-remove-a-server).

## Manage the collection with the REST API

Each server has these fields:

| Field | Required | Description |
|---|---|---|
| `name` | Yes | A unique name with 1 to 64 letters, digits, `.`, `_`, or `-`. It starts with a letter or a digit. The router uses it as the forward name. |
| `url` | Yes | The HTTP or HTTPS address of the MCP endpoint. Do not put credentials in the address. |
| `description` | No | What the server provides, in 1024 characters or fewer. Barn does not send it to the router. |
| `namespace` | No | The router namespace for the forward. The default is `default`. |

Add a server:

```bash
curl -X POST http://localhost:8180/api/v1/mcp-servers \
  -H 'Content-Type: application/json' \
  -d '{"name":"weather","url":"http://weather:8080/mcp","description":"Weather forecasts"}'
```

These endpoints manage the collection. They do not change the router:

| Endpoint | Result |
|---|---|
| `GET /api/v1/mcp-servers` | Lists the servers, sorted by name. |
| `GET /api/v1/mcp-servers/{name}` | Returns one server. |
| `POST /api/v1/mcp-servers` | Adds a server. Returns `409` if the name exists. |
| `PUT /api/v1/mcp-servers/{name}` | Replaces a server. The name cannot change. |
| `DELETE /api/v1/mcp-servers/{name}` | Removes a server. |

A server that is not valid returns `422` with the reason in `error.message`. An unknown name returns `404`.

## Add a server to the router with the REST API

```bash
curl -X POST http://localhost:8180/api/v1/mcp-servers/weather/apply \
  -H 'Content-Type: application/json'
```

The result shows what the router discovered:

```json
{
  "data": {
    "name": "weather",
    "available": true,
    "statusMessage": null,
    "toolsDiscovered": 3,
    "resourcesDiscovered": 0,
    "promptsDiscovered": 1
  },
  "error": null
}
```

If the router cannot reach the MCP server, the status is also `200`, `available` is `false`, and `statusMessage` contains the reason. The router keeps the forward.

| Status | Cause |
|---|---|
| `404` | The collection does not have this server. |
| `409` | The router already has a forward with this name. Barn does not replace it. |
| `422` | The router rejected the server, for example because of the namespace. |
| `502` | Barn has no router URL, cannot connect to the router, or received an error from the router. |

If the router does not answer in time, it can still add the forward. Use `wanaku forwards list` to check.

## Change or remove a server

Barn does not synchronize the collection with the router. When you update or remove a server in Barn, its forward does not change. To apply an update, or to remove a server from the router, first remove the forward:

```bash
wanaku forwards remove --name weather
```

To apply an update, then add the server to the router again.

## Next steps

- [Forward MCP servers](../cli/forwards.md): list and remove the forwards of the router.
- [Barn audit trail](audit-trail.md): find out when a server was changed or added to the router.
- [Backup, restore and upgrade](../operate/backup-and-upgrade.md): an export contains the collection.
