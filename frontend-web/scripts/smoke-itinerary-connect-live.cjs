const assert = require("node:assert/strict");
const { chromium } = require(process.env.PLAYWRIGHT_MODULE || "playwright");
const api = process.env.NEXT_PUBLIC_API_BASE_URL || "http://localhost:18081/api/v1";
const web = process.env.FRONTEND_ORIGIN || "http://localhost:3000";
const simulation = process.env.CONNECT_SIMULATION_URL;

(async () => {
  assert.ok(process.env.API_TEST_EMAIL && process.env.API_TEST_PASSWORD, "Set local test account credentials");
  const browser = await chromium.launch({ headless: true, channel: "msedge" });
  const page = await browser.newPage();
  page.setDefaultTimeout(45000);
  const errors = [];
  page.on("pageerror", e => errors.push(e.message));
  // Redirect transport for an isolated backend; never synthesize an application API response.
  await page.route("**/api/v1/**", route => {
    const original = new URL(route.request().url());
    return route.continue({ url: api + original.pathname.slice("/api/v1".length) + original.search });
  });
  let auth, tripId;
  const connected = () => page.waitForResponse(r => r.url().includes(`/trips/${tripId}/itinerary/connect`) && r.status() === 200);
  const request = async (method, path, data) => {
    const response = await page.request.fetch(api + path, {
      method, headers: { Authorization: `Bearer ${auth.token}` }, data,
    });
    assert.ok(response.ok(), `${method} ${path}: ${response.status()}`);
    return response.status() === 204 ? null : (await response.json()).data;
  };
  try {
    await page.goto(web + "/auth/login");
    await page.locator("#email").fill(process.env.API_TEST_EMAIL);
    await page.locator("#password").fill(process.env.API_TEST_PASSWORD);
    await page.getByRole("button", { name: "Đăng nhập", exact: true }).click();
    await page.waitForURL("**/trips");
    auth = await page.evaluate(() => JSON.parse(localStorage.getItem("auth-storage")).state);
    const provinces = (await request("GET", "/destinations?size=100")).content;
    const province = provinces.find(p => p.code === "48") || provinces.find(p => p.name === "Đà Nẵng");
    assert.ok(province);
    const suggestions = await request("GET", `/places/suggestions?provinceId=${province.id}&size=6`);
    const places = Array.isArray(suggestions) ? suggestions : suggestions.content;
    assert.ok(places.length >= 6);
    const trips = await request("GET", "/trips");
    const start = new Date(trips.context.evaluatedDate + "T00:00:00Z");
    start.setUTCDate(start.getUTCDate() + 7);
    const end = new Date(start); end.setUTCDate(end.getUTCDate() + 1);
    const firstDate = start.toISOString().slice(0, 10), lastDate = end.toISOString().slice(0, 10);
    const created = await request("POST", "/trips", {
      clientRequestId: crypto.randomUUID(), title: "Live itinerary connect check",
      destination: { name: province.name, provinceId: province.id }, startDate: firstDate, endDate: lastDate,
    });
    tripId = created.trip.id;
    for (const [date, members] of [[firstDate, places.slice(0, 3)], [lastDate, places.slice(3, 5)]])
      await request("POST", `/trips/${tripId}/places/batch`, { date, placeIds: members.map(p => p.id) });
    let response = connected();
    await page.goto(`${web}/trips/${tripId}/itinerary`);
    let result = (await (await response).json()).data;
    assert.equal(result.days.length, 2);
    assert.ok(result.days.every(d => d.route || d.routeErrorCode));
    if (simulation) assert.ok(result.days.every(d => d.route?.provider === "geoapify-routing"));
    console.log("LIVE ROUTES:", JSON.stringify(result.days.map(d => ({ date: d.date,
      optimization: d.optimization, provider: d.route?.provider ?? null, error: d.routeErrorCode }))));
    console.log("PASS LIVE UI: automatic connect calls the real backend and returns two independent days");
    await page.getByRole("status").filter({ hasText: "Đang nối tuyến" }).waitFor({ state: "hidden" });

    if (simulation) await page.request.post(simulation + "/__test/state?failed=true");
    const picker = page.locator("details");
    await picker.locator("summary").click();
    await picker.getByLabel("Tìm địa điểm", { exact: true }).fill(places[5].name);
    await picker.getByRole("button", { name: "Tìm", exact: true }).click();
    response = connected();
    await picker.locator("article").filter({ has: page.getByRole("heading", { name: places[5].name, exact: true }) })
      .getByRole("button", { name: "Thêm", exact: true }).click();
    result = (await (await response).json()).data;
    assert.equal(result.itinerary.days.find(d => d.date === firstDate).stops.length, 4);
    console.log("PASS LIVE UI: adding a stop recalculates and saves the day through /connect");
    if (simulation) {
      assert.equal(result.days.find(d => d.date === firstDate).route, null);
      assert.equal(result.days.find(d => d.date === firstDate).routeErrorCode, "NAV_004");
      await page.waitForLoadState("networkidle");
      await page.getByRole("status").filter({ hasText: "Đang nối tuyến" }).waitFor({ state: "hidden" });
      await page.request.post(simulation + "/__test/state?failed=false");
      response = connected();
      await page.getByRole("button", { name: "Tải tuyến đường", exact: true }).click();
      result = (await (await response).json()).data;
      assert.ok(result.days.every(d => d.route?.provider === "geoapify-routing"));
      console.log("PASS LIVE UI: provider HTTP 503 leaves the schedule intact; retry restores route geometry");
    }
    await page.getByRole("status").filter({ hasText: "Đang nối tuyến" }).waitFor({ state: "hidden" });
    const handles = page.getByTestId("itinerary-day-1").getByLabel("Kéo để sắp xếp");
    await handles.first().scrollIntoViewIfNeeded();
    const source = await handles.first().boundingBox(), target = await handles.nth(1).boundingBox();
    response = page.waitForResponse(r => r.url().endsWith("/itinerary/connect") && r.status() === 200
      && r.request().postDataJSON().optimize === false);
    await page.mouse.move(source.x + source.width / 2, source.y + source.height / 2);
    await page.mouse.down();
    await page.mouse.move(target.x + target.width / 2, target.y + target.height / 2, { steps: 15 });
    await page.mouse.up();
    result = (await (await response).json()).data;
    assert.ok(result.days.every(d => d.optimization === "PRESERVED"));
    const saved = await request("GET", `/trips/${tripId}/itinerary`);
    assert.deepEqual(saved.days.map(d => d.stops.map(s => s.placeId)), result.itinerary.days.map(d => d.stops.map(s => s.placeId)));
    assert.deepEqual(errors, []);
    console.log("PASS LIVE UI: manual order persists with optimize=false; no browser runtime errors");
  } finally {
    try {
      if (simulation) await page.request.post(simulation + "/__test/state?failed=false");
      if (tripId && auth) {
        const latest = await request("GET", `/trips/${tripId}`);
        await request("DELETE", `/trips/${tripId}?version=${latest.trip.version}`);
      }
      if (auth) await request("POST", "/auth/logout", { refreshToken: auth.refreshToken });
    } finally { await browser.close(); }
  }
})().catch(error => { console.error(error.message); process.exitCode = 1; });
