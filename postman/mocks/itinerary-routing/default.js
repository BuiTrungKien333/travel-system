// Synthetic transport fixture only; its geometry is not a verified road route.
const http = require("node:http");
let failed = false;
let calls = 0;
http.createServer((request, response) => {
  const url = new URL(request.url, "http://localhost");
  response.setHeader("Content-Type", "application/json");
  if (url.pathname === "/__test/state") {
    if (request.method === "POST") failed = url.searchParams.get("failed") === "true";
    response.end(JSON.stringify({ failed, calls }));
    return;
  }
  if (url.pathname !== "/v1/routing") {
    response.writeHead(501); response.end("{}"); return;
  }
  calls++;
  if (failed) { response.writeHead(503); response.end("{}"); return; }
  const points = (url.searchParams.get("waypoints") || "").split("|").map(p => p.split(",").map(Number));
  if (points.length < 2 || points.some(p => p.length !== 2 || p.some(v => !Number.isFinite(v)))
      || !["drive", "motorcycle"].includes(url.searchParams.get("mode"))
      || !["balanced", "short"].includes(url.searchParams.get("type"))
      || url.searchParams.get("optimize_stops") !== "false") {
    response.writeHead(501); response.end("{}"); return;
  }
  const legs = points.slice(1).map(() => ({ distance: 1000, time: 120,
    steps: [{ from_index: 0, to_index: 1, distance: 1000, time: 120,
      instruction: { type: "DestinationReached", streets: [] } }] }));
  response.end(JSON.stringify({ results: [{ mode: url.searchParams.get("mode"), units: "metric", country_code: ["vn"],
    waypoints: points.map(([lat, lon], i) => ({ original_index: i, location: [lon, lat] })),
    distance: legs.length * 1000, time: legs.length * 120, legs,
    geometry: points.slice(1).map(([lat, lon], i) => [{ lat: points[i][0], lon: points[i][1] }, { lat, lon }]) }] }));
}).listen(Number(process.env.PORT || 18766), "127.0.0.1");
