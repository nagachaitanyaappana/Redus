# Rust API project template

A Redus Rust API project is a native service embedded in `libredus_core.so`. It is not a general runner for arbitrary Rust source or uploaded executables.

Each project receives one managed SQLite database. Redus creates the `items` table automatically when the service starts.

## Routes

| Method | Route | Purpose |
| --- | --- | --- |
| GET | `/api/health` | Health status and uptime |
| GET | `/api/info` | Runtime and database details |
| GET | `/api/routes` | Route listing |
| GET | `/api/items` | List up to 500 items |
| POST | `/api/items` | Create an item |
| PUT | `/api/items/:id` | Update an item |
| DELETE | `/api/items/:id` | Delete an item |
| GET | `/api/echo?msg=hello` | Echo a query parameter |

## Examples

Set `BASE_URL` to the local or LAN URL shown by the project card.

```bash
curl "$BASE_URL/api/health"
curl "$BASE_URL/api/items"

curl -X POST "$BASE_URL/api/items" \
  -H "Content-Type: application/json" \
  -d '{"name":"first task"}'

curl -X PUT "$BASE_URL/api/items/1" \
  -H "Content-Type: application/json" \
  -d '{"name":"updated task"}'

curl -X DELETE "$BASE_URL/api/items/1"
```

The API validates JSON, requires a non-empty name of at most 200 bytes, and persists records in the project's SQLite database. The database appears in the Databases tab and can be inspected or exported there.

## LAN warning

LAN mode is unauthenticated plain HTTP. The CRUD endpoints can create, modify and delete records. Only enable LAN mode on a trusted network and stop the project when sharing is no longer needed.
