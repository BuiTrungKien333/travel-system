# WeGo Admin verification guide

Use this guide to review a change to the Admin console before merging it. It covers browser interactions, data states, the mobile layout, and what information to record when reporting an issue.

## Choose an environment

| Environment | Use it for | Data source |
| :--- | :--- | :--- |
| Playwright fixture | Repeatable checks of login, account actions, catalog moderation, and telemetry | Loopback test server with predictable responses |
| Local demo | Manual checks with the backend and a database | Demo accounts and records in local PostgreSQL |
| Local provider integration | Confirming live search, indexing, or AI execution data | Local backend with the intended provider and database configuration |

Run the Playwright suite from `frontend-web/admin`. It starts its own Next.js app on port `3101` and its loopback fixture on port `19091`. For a manual demo, follow the [Admin quick start](./README.md#-quick-start).

## Before opening the console

- Start the correct backend profile for the scenario.
- Run the demo seed if the scenario requires local demo accounts.
- Check the backend health endpoint and open `/admin/login` at the configured Admin origin.
- Confirm that the admin account belongs to the database used by the running backend.
- Choose a test account or place that you are allowed to edit for any scenario involving writes.
- Note the browser width, especially when verifying a mobile layout.

## Sign-in and session

### Check the form using a keyboard

1. Open `/admin/login` in a signed-out browser.
2. Use Tab to move between the email field, password field, visibility button and submit button.
3. Confirm the focus indicator is visible at each stop.
4. Activate the visibility button and check that the existing password text stays in the input.
5. Activate it again to mask the password, then submit valid admin credentials.
6. Confirm the Dashboard loads and the signed-in account appears in the top bar on a wide screen.

### Check restricted access and logout

1. Open a protected URL while signed out and check for the login screen.
2. In the local environment, try an ordinary user account and check that the console displays the access error.
3. Sign in as an admin and open the console in a second tab.
4. Sign out from the first tab and verify that protected content in the second tab becomes inaccessible.

## Dashboard

### Compare reporting periods

1. Open the Dashboard and note the selected period.
2. Switch to 7 days and check the notes for period-based metrics.
3. Switch to 90 days and check that the notes describe the new period.
4. Read the snapshot time before comparing the figures with a separate run.
5. Wait for the reload action to finish before recording the refreshed values.

### Interpret data states

| Display | How to interpret it |
| :--- | :--- |
| A metric reads `0` | The current result is zero. Record it as zero. |
| A chart shows **Dữ liệu mẫu** | The chart is illustrative. Record the badge alongside any screenshot. |
| **Đang chờ lần kiểm tra đầu** | Integration status is waiting for its first saved check. |
| A provider reports an issue | Inspect the card for that provider and note whether other dashboard data still loads. |
| A value displays `—` | The UI has no value for that field. Check the surrounding status and notes. |

## Accounts

### Search and review

1. Search with a known test email and compare the result count to the rows shown.
2. Clear the search or return to the full list and test pagination.
3. Open **Quản lý** on a test account. Compare the dialog name and email with the row you selected.
4. Use **Hủy** and confirm the original role and lock state still appear in the list.
5. Reopen the dialog and save a permitted change to the test account.
6. Check the success message and verify that the row reflects the saved change.

### Check account safeguards

| Scenario | Expected behavior |
| :--- | :--- |
| Open your own account row | The action for changing your own role or lock state is disabled. |
| Choose a role for an unverified account | The admin promotion option is unavailable. |
| Save a version that has changed | The UI reports a conflict. Reload the record before deciding whether to retry. |
| Search with a value absent from the database | The empty-state message appears and the search controls remain usable. |

## Place catalog

### Filter and open a record

1. Open **Quản lý địa điểm**.
2. Select a province and check that the result list reflects that selection.
3. Combine the province with an approval status or tag and note how the result count changes.
4. Use **Xóa bộ lọc** to return to the initial query.
5. Open a test place in the editor, check its name, and close the editor.

### Exercise the moderation flow

1. Select a test record marked **Chờ duyệt**.
2. Open **Duyệt** and verify the confirmation names the selected place.
3. Confirm the action and check that the row becomes **Đã duyệt**.
4. Use **Lưu trữ** on a test record intended for this scenario.
5. Use the archived filter to locate the record and confirm **Khôi phục** is offered.
6. Restore the place and verify its status returns to pending review.

## AI knowledge base

### Read the catalog

The inventory shows each place's source, verification scope, tags, and embedding status. Read the verification scope before treating all information in a record as confirmed.

| Index status | What to review |
| :--- | :--- |
| `CURRENT` | The current embedding is available for that record. |
| `STALE` | Check whether the record changed since its embedding was indexed. |
| `MISSING` | Check eligibility and whether indexing has run for this record. |
| `OUT_OF_SCOPE` | Review the record's eligibility. |

### Check retrieval separately from indexing

1. In **Thử truy vấn RAG**, enter a short place-search phrase.
2. Choose a province when the test concerns one destination.
3. Apply an exclusion tag if the selected scenario calls for it.
4. Inspect the returned retrieval mode and the result list.
5. Reset the search and check that the form and previous result clear.

Opening the index confirmation is enough to verify that the control works. Confirming the operation can call the configured embedding provider. For a UI-only check, cancel the confirmation.

### Read execution details

1. Open **Nhật ký thực thi AI**.
2. Check the MongoDB status and pending synchronization count.
3. When data is available, expand one execution and note its status and duration.
4. Read the stage name, source, model, attempts, retry count and reason for the step you are investigating.
5. Compare the stage source and reason before attributing a result to a particular provider.

**MongoDB chưa bật** and **MongoDB không khả dụng** are distinct from a successful response with no runs. Record the displayed status along with an empty execution list.

## Check responsive layouts

| Width | What to inspect |
| :--- | :--- |
| 320 px | The page stays within the browser width. Labels and actions remain readable. |
| 390 px | Open the account, place and knowledge listings. Each mobile row groups its related fields and actions. |
| 768 px and wider | Compare the desktop column headings and check that the rows show the same data. |
| 1440 px | Verify the sidebar highlighting, Dashboard metric grid, tables, and dialog spacing. |

For the knowledge page, check both the place inventory and an expanded AI execution. Verify the embedding status on the inventory row and the labeled details for each execution stage. The mobile arrangement should still expose the action for the intended record.

## Record a review result

Copy this template into the issue or review comment when a scenario needs follow-up.

```text
Page and scenario:
Environment and browser width:
Starting record state:
Steps to reproduce:
Expected result:
Observed result:
HTTP status or application error code, if available:
Screenshot or recording:
```

Use demo data in shared screenshots. See the [README troubleshooting section](./README.md#troubleshooting) for configuration errors and the [automated checks](./README.md#-testing--verification) for test commands.

## Run focused automated checks

The browser suite lives in [admin.spec.ts](./tests/e2e/admin.spec.ts). Its fixtures are test data. Run these commands from `frontend-web/admin` after installing the dependencies.

```powershell
npm run type-check
npm run lint
npm test
```

Use the full browser suite when changes affect navigation, session behavior or shared components:

```powershell
npm run test:e2e
```

For a narrower check in PowerShell, run the Playwright executable with part of an existing test name:

```powershell
node node_modules/@playwright/test/cli.js test --grep 'narrow viewport'
node node_modules/@playwright/test/cli.js test --grep 'Mongo telemetry'
```

| Change you are reviewing | Start with |
| :--- | :--- |
| Login or navigation styling | Protected navigation, regular-user rejection and admin sign-in. |
| Account table or dialog | Search, role and lock updates, version conflict and narrow viewport. |
| Sidebar or route titles | Open all four workspace pages and check the active link on each. |
| Knowledge or telemetry layout | Open and close the index confirmation, expand a run, then check the outage state. |
| Client session handling | Expiration, cross-tab refresh and cross-tab logout. |

## Repeat checks after a provider error

### Retrieval returns a fallback

1. Keep the query, selected province and excluded tags so you can repeat the same request.
2. Record whether the page reports a hybrid result, a lexical result without current embeddings, or a lexical fallback.
3. If embeddings are missing, look at the index status in the inventory for the expected destination.
4. If the provider is unavailable, check the configured environment before repeating a live query.
5. Compare the retrieval label and returned records when trying again. A changed result can reflect a changed inventory or provider status.

### Telemetry is unavailable

1. Record the reporting period and the status badge.
2. Distinguish a disabled configuration from an unavailable connection.
3. Check whether the UI removes execution rows during the outage.
4. Use **Tải telemetry** once the connection has recovered.
5. Verify that rows return when available and record the pending count.
6. Open a returned execution and verify its details belong to that run.

| Observe | Keep in the review note |
| :--- | :--- |
| Unavailable during a reload | Status badge, message and active period. |
| Available with no runs | Period, zero total and empty-state message. |
| Available after reconnecting | Whether rows returned and how many events still show as pending. |
| A stage without a model | Stage source, reason and the displayed placeholder. |

## Compare desktop and mobile results

Use the same fixture record and filters for both viewports. A different result set makes it hard to tell whether the layout or the data changed.

1. On desktop, open a test record and note its visible name, status and available actions.
2. Resize to a phone width without switching accounts or resetting filters.
3. Confirm the same record and status are visible in the stacked row.
4. Open a dialog from that row and check its title and selected record.
5. Cancel the operation. Resize back to desktop and confirm the row still represents the same record.

Pay particular attention to long place names, source URLs, and model names. These should wrap within their columns or stacked groups. Test keyboard focus after resizing, especially when the visible label and action move to different lines.
