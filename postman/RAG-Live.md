# WeGo — Live AI RAG Collection (Gemini)

End-to-end API collection verifying the live **Catalog → Embedding & Indexing → Hybrid Search → Intent Extraction → Draft Preview & Apply** pipeline against a real backend.

## Prerequisites

1. Start PostgreSQL (`pgvector`) and Backend with profile `dev` (`.\scripts\Start-Dev.ps1`) or `rag-demo` (`.\scripts\Start-RagDemo.ps1 -Port 18081`).
2. Set backend environment variables:
   - `GEMINI_API_KEY`, `MAPBOX_ACCESS_TOKEN`
   - `WEATHER_PROVIDER=open-meteo`
   - `RAG_EMBEDDING_MODEL=gemini-embedding-001` (optional: `RAG_INTENT_MODEL=gemini-2.5-flash-lite`)
3. Have verified `USER` and `ADMIN` accounts, plus approved Đà Nẵng (province code `48`) places in the catalog.

## Import & Run

- **Postman:** Import [WeGo.RAG-live.postman_collection.json](./WeGo.RAG-live.postman_collection.json) and [WeGo.RAG-live.postman_environment.json](./WeGo.RAG-live.postman_environment.json).
- **Bruno:** Import the same collection JSON and [WeGo.RAG-live.bruno_environment.json](./WeGo.RAG-live.bruno_environment.json).
- Run the backend on `http://localhost:18081`, the concrete origin in the requests. The login requests contain demo credentials in **Body**. Edit the email and password there if you use other dev accounts. Set request timeout `>= 75s`, and execute groups `01` → `05`:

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
