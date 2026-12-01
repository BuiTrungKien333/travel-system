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

## Diagnose the first failing group

Run the groups in order in the same selected environment. Requests in later groups reuse values captured from earlier responses, including the access tokens, province ID, trip ID, and draft ID.

| First failure | What to inspect | Where to resume |
| :--- | :--- | :--- |
| Health check fails | Compare the port in `baseUrl` with the port printed by the startup script. | Start again at group `01`. |
| Login or catalog fails | Check that the accounts belong to the database for the running profile. Confirm the destination lookup finds province code `48`. | Rerun group `01` to populate session and province variables. |
| Index reports failed items | Read `updated`, `skipped`, and `failed` in the index response. Check the embedding configuration and backend logs before running search. | Repeat the index step in group `02`. |
| Search returns matches but the hybrid assertion fails | Inspect `retrievalMode` and `fallbackReason`, and check whether at least one match has `semanticMatch=true`. | Rerun the hybrid search in group `02` after checking the index. |
| Draft succeeds but a provider assertion fails | Check route metadata, weather provider, and the source and reason recorded in `executionReport.stages`. | Rerun the affected draft request in group `04`. |

## Record and clean up a run

1. Record the backend profile, port, and the first failing request name, if any.
2. For an index or retrieval issue, record the index counts and the retrieval mode returned by the failing request.
3. For a draft issue, record the reported route source and the execution stage that fell back. Copy only the response fields needed to reproduce the issue.
4. If group `04` created a trip, keep its `ragTripId` in the selected environment and run group `05`. The cleanup reads the current trip version, submits the delete, and checks that a later read returns `404`.

Keep tokens and account passwords out of shared screenshots and exported run summaries.
