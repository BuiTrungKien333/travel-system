# WeGo — Live AI RAG Collection (Gemini)

Use this collection to verify the live RAG workflow against a running backend. It starts with the approved catalog, builds the embedding index, tests hybrid search and intent extraction, then previews and applies a trip draft.

## Prerequisites

1. From the repository root, start the backend and its PostgreSQL database with `pgvector`. Use `./scripts/Start-Dev.ps1` for `dev` (port `18081`) or `./scripts/Start-RagDemo.ps1` for `rag-demo` (port `18080`).
2. Set backend environment variables:
   - `GEMINI_API_KEY`, `MAPBOX_ACCESS_TOKEN`
   - `WEATHER_PROVIDER=open-meteo`
   - `RAG_EMBEDDING_MODEL=gemini-embedding-001` (optional: `RAG_INTENT_MODEL=gemini-2.5-flash-lite`)
3. Have verified `USER` and `ADMIN` accounts, plus approved Đà Nẵng (province code `48`) places in the catalog.

## Import & Run

- **Postman:** Import [WeGo.RAG-live.postman_collection.json](./WeGo.RAG-live.postman_collection.json) and [WeGo.RAG-live.postman_environment.json](./WeGo.RAG-live.postman_environment.json).
- **Bruno:** Import the same collection JSON and [WeGo.RAG-live.bruno_environment.json](./WeGo.RAG-live.bruno_environment.json).
- Set `baseUrl` to the address of the backend you started, without `/api/v1`. Fill in `adminEmail`, `adminPassword`, `userEmail`, and `userPassword` in your local environment. Set the request timeout to at least 75 seconds, then run groups `01` through `05` in order.

| Group | Covered Flow |
| :--- | :--- |
| `01` Session & Catalog | Health check, auth, approved catalog inspection, `USER` index rejection |
| `02` Index & Hybrid Search | Embedding index (`updated`/`skipped`/`failed`, `CURRENT`), hybrid search, `BEACH` tag exclusion |
| `03` Intent Extraction | Vietnamese natural-language intent parsing (`province=48`, 2 days, exclusions) & validation |
| `04` Draft Preview & Apply | Natural-language preview, form-based trip draft creation, apply & stop order verification |
| `05` Cleanup | Soft-delete test trip with version check and verify `404` on re-read |

## Key Verification Fields

- `retrievalMode=HYBRID`, `semanticMatch=true`, `indexStatus=CURRENT` confirm live vector retrieval.
- `metadata.routeSource=MAPBOX_DRIVING` and `weather.provider=open-meteo` confirm live routing and weather.
- Inspect `executionReport.stages` and `fallbackReason` if any provider assertion fails.
