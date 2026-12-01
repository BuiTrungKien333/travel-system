# Mobile Maps, Places and Weather Integration

## Providers

- Geoapify Geocoding API searches place names and addresses. Its API key stays on the backend.
- Geoapify Routing API returns ordered travel routes and encoded polylines. Its API key stays on the backend.
- `react-native-maps` renders Google Maps on Android and iOS. Its platform SDK keys are embedded in native builds and must be restricted to this app; they are not private server credentials.
- Weather uses the existing Open-Meteo backend provider and needs no API key.

Geoapify's results are based on OpenStreetMap/open data and may be stored under its terms, provided the required Geoapify and data-source attribution remains visible. The mobile search results and map overlay display `Powered by Geoapify · © OpenStreetMap contributors`.

## Backend configuration

Set `GEOAPIFY_API_KEY` in the backend environment. Enable Geocoding and Routing APIs for that key in Geoapify MyProjects. The maps endpoints return HTTP 503 when it is missing.

`GET /api/v1/places/search?query=...&latitude=...&longitude=...` performs a Vietnam-filtered search; coordinates are optional but must be supplied together. If supplied, they bias results by proximity. `radiusMeters` optionally sets the bias circle.

`POST /api/v1/routes` accepts origin, destination, optional intermediate points, and a travel mode (`DRIVE`, `WALK`, `BICYCLE`, or `TWO_WHEELER`). The API preserves waypoint order and returns distance in meters, duration in seconds, and a precision-5 encoded polyline.

## Mobile map setup

Set `GOOGLE_MAPS_ANDROID_API_KEY` and `GOOGLE_MAPS_IOS_API_KEY` in the mobile environment before building. Restrict the Android key to package `com.travel.mobile`, the debug/release signing SHA-1 fingerprints, and Maps SDK for Android. Restrict the iOS key to bundle ID `com.travel.mobile` and Maps SDK for iOS. Keep these separate from `GEOAPIFY_API_KEY`.

Rebuild the native app after changing either key (`npx expo run:android`, `npx expo run:ios`, or EAS development build). Expo's `react-native-maps` integration can also be tried in Expo Go.

## Weather

Mobile uses `GET /api/v1/public/weather/forecast`, based on coordinates from the selected trip day's first mapped stop. The backend defaults to Open-Meteo (`WEATHER_PROVIDER=open-meteo`). A day without a geocoded stop cannot request weather, and dates outside the provider's forecast range may have no result.

## Billing

Geoapify has plan-based quotas and credit usage. Check current plan limits and pricing before using the integration beyond development; set usage limits in the provider console. Google Maps Platform map rendering also uses its own billing and quota rules. Keep the Places/Routing server key separate from the Android/iOS map display keys.

## Verify the backend from Postman

Use the address of your local backend for `baseUrl`, typically `http://localhost:18081` when started with `Start-Dev.ps1`. For place search and routing, send a Bearer token for an account with the `maps:use` permission.

### Search near a known location

Send a request with the query and both coordinates. Enter the query in the Postman **Params** tab so Postman encodes the text.

| Parameter | Example |
| :--- | :--- |
| Route | `GET {{baseUrl}}/api/v1/places/search` |
| `query` | `Bảo tàng Đà Nẵng` |
| `latitude` | `16.0592` |
| `longitude` | `108.2464` |
| `radiusMeters` | `5000` |

Inspect the results in `data`. To exercise search without a location bias, remove both coordinate parameters and the radius. The controller accepts query text between 2 and 200 characters and a radius between 1,000 and 50,000 meters.

### Calculate a route

Send `POST {{baseUrl}}/api/v1/routes` with this JSON body:

```json
{
  "origin": { "latitude": 16.0592, "longitude": 108.2464 },
  "destination": { "latitude": 16.0665, "longitude": 108.2230 },
  "travelMode": "DRIVE"
}
```

Check `data.distanceMeters`, `data.durationSeconds`, and `data.encodedPolyline`. Use a precision-5 decoder when drawing that polyline. To test a multi-stop route, add an `intermediates` array of coordinate objects in the intended visit order.

### Check hourly weather

Send `GET {{baseUrl}}/api/v1/public/weather/forecast` with `latitude=16.0592`, `longitude=108.2464`, and `includeHourly=true`. Omit the dates to test the default forecast for today. To test a trip day, set `startDate` and `endDate` to that date in `YYYY-MM-DD` format and choose a date within the provider forecast range.

## Narrow down an integration issue

| Symptom | Where to check |
| :--- | :--- |
| Search or routing returns 401 or 403 | Confirm the request carries a current Bearer token and the account has `maps:use`. |
| Search or routing returns 503 | Check the Geoapify configuration and provider status on the backend. |
| Route JSON is present but the map surface is blank | Check the native Maps SDK key for the platform and signing configuration used to build the app. |
| Forecast works in Postman but the trip screen has no forecast | Check that the selected day's first mapped stop has coordinates and that its date is within the forecast window. |
