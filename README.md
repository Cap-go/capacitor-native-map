# @capgo/capacitor-native-map

<a href="https://capgo.app/?ref=plugin_native_map"><img src="https://capgo.app/readme-banner.svg?repo=Cap-go/capacitor-native-map" alt="Capgo - Instant updates for Capacitor" /></a>

<div align="center">
  <p><b>Capgo</b>: push fixes to your Capacitor users in minutes, build signed iOS and Android apps without a Mac, and roll back in one click.</p>
  <h2><a href="https://capgo.app/register/?ref=plugin_native_map">➡️ Get started for free</a></h2>
  <p>14-day free trial</p>
</div>

Native maps for Capacitor: Google Maps on Android, Apple MapKit on iOS, and a web fallback.

<div align="center">
  <h2><a href="https://capgo.app/?ref=plugin_native_map"> ➡️ Get instant updates for your app with Capgo</a></h2>
  <h2><a href="https://capgo.app/consulting/?ref=plugin_native_map"> Missing a feature? We can build the plugin for you</a></h2>
</div>

![NPM Version](https://img.shields.io/npm/v/%40capgo%2Fcapacitor-native-map)
![NPM Downloads](https://img.shields.io/npm/dy/%40capgo%2Fcapacitor-native-map)
![GitHub Repo stars](https://img.shields.io/github/stars/Cap-go/capacitor-native-map)
![GitHub Actions Workflow Status](https://img.shields.io/github/actions/workflow/status/Cap-go/capacitor-native-map/.github%2Fworkflows%2Ftest.yml)
![GitHub License](https://img.shields.io/github/license/Cap-go/capacitor-native-map)
![Maintenance](https://img.shields.io/maintenance/yes/2026)

**One TypeScript API for native maps in Capacitor apps:** Google Maps on Android, Apple MapKit on iOS, and Google Maps JS on the web. Ship markers, camera moves, shapes, clustering, search, and events from a single integration.

<table align="center">
  <tr>
    <th>iOS · Apple MapKit</th>
    <th>Android · Google Maps</th>
  </tr>
  <tr>
    <td><img src="https://raw.githubusercontent.com/Cap-go/capacitor-native-map/main/assets/readme-demo-ios.webp" width="260" alt="Demo tour recorded on the iOS simulator: store locator, delivery zones, route, clustering, 3D camera and map types" /></td>
    <td><img src="https://raw.githubusercontent.com/Cap-go/capacitor-native-map/main/assets/readme-demo-android.webp" width="260" alt="Demo tour recorded on the Android emulator: store locator, delivery zones, route, clustering, 3D camera and map types" /></td>
  </tr>
</table>

<p align="center"><sub>Recorded on a real iOS simulator and Android emulator with the <a href="./example-app">example app</a>'s demo tour. Code for each step: <a href="#demos-for-ios-and-android">Demos for iOS and Android</a>.</sub></p>

Docs: [Native Map plugin](https://capgo.app/docs/plugins/native-map/) · Tutorial: [capacitor-native-map](https://capgo.app/plugins/capacitor-native-map/)

## Built and maintained with AI

We build, improve and fix our plugins with heavy use of AI, so issues usually get fixed in under a day and pull requests get feedback the same day. A human still reviews, tests and merges 50+ pull requests daily.

- Most plugin issues get a fix pull request the same day, often within a couple of hours, and are usually resolved in one to two days.
- Every pull request goes through our AI review system, usually within minutes.
- Our AI pre-checks tests, code review, conventions and security, then a human reviews, tests and merges.
- A human, Martin, reviews, tests and merges 50+ pull requests every day.
- In the last 90 days, 95% of plugin issues were resolved.

[Learn more about how we build with AI](https://capgo.app/docs/plugins/ai-engineering/)

## Why use it

- **Single API** on iOS, Android, and web (`NativeMap.create`, shared listeners, shared types).
- **Native map performance** on mobile (platform map views, not a WebView map).
- **Custom map UI** with `toBack`: render the native map behind a transparent WebView and build controls in HTML.
- **Capacitor 9** with TypeScript 6 and an example app you can run locally.

## Features

| Area | Highlights |
| --- | --- |
| **Map lifecycle** | Create, destroy, resize, `show` / `hide`, `updateLayout`, scroll sync with Ionic |
| **Background mode** | `toBack` compositing, multi-touch passthrough on transparent HTML (pinch, rotate, tilt, pan) |
| **Camera** | Center, zoom, bearing, tilt, fit bounds, min/max zoom |
| **Markers** | Add/update/remove, drag, selection, callouts, clustering |
| **Overlays** | Polygons, polylines, circles, tile overlays (platform-dependent) |
| **Events** | Map/marker/shape clicks, camera idle/move, clusters, my location |
| **Extras** | Snapshots, autocomplete/places search, geocode/reverse geocode |

## Use cases

- Store locators and field-service maps with live GPS
- Delivery and fleet dashboards with markers and routes
- Event venues, real-estate listings, and travel apps
- Custom-branded map UIs (search bars, filters, bottom sheets) over a native map

## Compatibility

| Plugin version | Capacitor compatibility | Maintained |
| -------------- | ----------------------- | ---------- |
| v9.\*.\*       | v9.\*.\*                | ✅          |
| v8.\*.\*       | v8.\*.\*                | On demand   |

> **Note:** The major version of this plugin follows the major version of Capacitor. Use the version that matches your Capacitor installation (for example, plugin v9 for Capacitor 9).

| Platform | Map engine | API key |
| --- | --- | --- |
| **iOS** | Apple MapKit | Not required for the map |
| **Android** | Google Maps SDK | `GOOGLE_MAPS_API_KEY` in the app manifest |
| **Web** | Google Maps JavaScript API | `apiKey` + `config.mapId` on `create` |

Requires **Capacitor 9+**. Plugin major version follows Capacitor (this package is **v9**).

## Migrating from v8 to v9

v9 of `@capgo/capacitor-native-map` targets Capacitor 9. Update Capacitor and this plugin together, then sync the native projects:

```bash
npm install @capacitor/core@^9.0.0 @capacitor/cli@^9.0.0 @capacitor/ios@^9.0.0 @capacitor/android@^9.0.0 @capgo/capacitor-native-map@^9.0.0
npx cap sync
```

Capacitor 9 needs Node.js 24+, iOS 16+ (Xcode 27) and Android minSdk 26 / compileSdk 37. Follow the official [Capacitor 9 update guide](https://capacitorjs.com/docs/updating/9-0) for the app side changes.

No plugin API was removed: the JavaScript API of v9 is the same as v8.

## Install

```bash
bun add @capgo/capacitor-native-map
bunx cap sync
```

To use `NativeMapSurface` / `<native-map-canvas>` on iOS or Android, turn it on in your Capacitor config, then sync. With Swift Package Manager and Gradle there is nothing else to install or edit: the sync hook adds the native code. CocoaPods needs one extra step, below. Apps using only the classic map API leave it off and ship no extra code.

```ts
import type { CapacitorConfig } from '@capacitor/cli';
import type { NativeMapPluginConfig } from '@capgo/capacitor-native-map';

const config: CapacitorConfig = {
  plugins: {
    NativeMap: {
      nativeSurface: true,
    } satisfies NativeMapPluginConfig,
  },
};

export default config;
```

```bash
npx cap sync
```

- **CocoaPods**: the sync hook only configures Swift Package Manager and Gradle. Install Native Surface in the app, then select this plugin's `NativeSurface` subspec in your app target in `ios/App/Podfile`, next to the generated pods, and sync again:

  ```sh
  npm install @capgo/capacitor-native-surface@^9.1.0
  ```

  ```ruby
  pod 'CapgoCapacitorNativeMap/NativeSurface', :path => '../../node_modules/@capgo/capacitor-native-map'
  ```

- **Swift Package Manager** with this option on needs `@capacitor/cli` 9.1.1 or later.
- **Upgrading**: Native Surface is now off until you set `nativeSurface: true`. If your app installed `@capgo/capacitor-native-surface` directly, set the option, and remove that dependency or upgrade it to `^9.1.0` (older versions lack the API this plugin calls).

## iOS (MapKit)

No Google Maps API key is required on iOS. Add location usage strings to `Info.plist` if you enable current location:

```xml
<key>NSLocationWhenInUseUsageDescription</key>
<string>We use your location to show you on the map.</string>
```

Sync the plugin with CocoaPods or Swift Package Manager (both are supported).

## Android (Google Maps)

1. Create a Google Maps SDK for Android key in [Google Cloud Console](https://console.cloud.google.com/).
2. Set the key on the application `meta-data` entry (see `example-app/android/app/src/main/AndroidManifest.xml`):

```xml
<meta-data
    android:name="com.google.android.geo.API_KEY"
    android:value="${GOOGLE_MAPS_API_KEY}" />
```

3. Provide `GOOGLE_MAPS_API_KEY` when building (Gradle manifest variable in `example-app/android/app/build.gradle`).

## Usage

### Embedded map

```ts
import { NativeMap } from '@capgo/capacitor-native-map';

const map = await NativeMap.create({
  id: 'main-map',
  element: document.getElementById('map')!,
  apiKey: 'YOUR_GOOGLE_MAPS_API_KEY',
  config: {
    center: { lat: 37.7749, lng: -122.4194 },
    zoom: 12,
  },
});

map.setOnMapClickListener((e) => console.log('click', e.latitude, e.longitude));
```

### Background map (`toBack`) with HTML overlay

```ts
const map = await NativeMap.create({
  id: 'overlay-map',
  toBack: true,
  apiKey: 'YOUR_GOOGLE_MAPS_API_KEY',
  config: {
    center: { lat: 37.7749, lng: -122.4194 },
    zoom: 12,
    x: 0,
    y: 0,
    width: window.innerWidth,
    height: window.innerHeight,
  },
});

await map.updateLayout({ x: 0, y: 0, width: window.innerWidth, height: window.innerHeight });
await map.hide();
await map.show();
```

The [example app](./example-app) opens in **overlay (`toBack`)** mode by default.

### NativeSurface integration (`NativeMapSurface` & `<native-map-canvas>`)

`@capgo/capacitor-native-map` registers both a **Mode A GPU-to-Canvas producer (`native-map`)** and a **Mode B same-layer native view provider (`native-map-view`)** through Native Surface (enable it with `plugins.NativeMap.nativeSurface: true`, see [Install](#install)):

- **Mode A (`mode: 'canvas'`)**: Streams interactive native map frames (Apple MapKit snapshots + pin clustering on iOS; hardware-accelerated map + optional Google Maps snapshot compositing on Android) into a real DOM `<canvas>` at 60 FPS with normal CSS `z-index`, `border-radius`, transforms, and scrolling.
- **Mode B (`mode: 'same-layer'`)**: Embeds a genuine 3D vector `MKMapView` (iOS) or Google `MapView` (Android) via `NativeViewController`.

On iOS, canvas mode raises the minimum zoom when needed to keep the MapKit snapshot, including the extra area for panning, within half the world on each axis. A request for zoom 1 or 2 can therefore return a higher zoom, depending on the canvas dimensions. This limit does not apply to same-layer maps.

```ts
import { NativeMapSurface, defineNativeMapCanvasElement } from '@capgo/capacitor-native-map';

// Mode A: 60 FPS GPU-to-Canvas map with pan, pinch-to-zoom, and clustered markers
const canvasMap = new NativeMapSurface(document.getElementById('map-canvas')!, {
  mode: 'canvas',
  lat: 37.7749,
  lng: -122.4194,
  zoom: 12,
  nearbyPins: 500,
});
await canvasMap.start();
await canvasMap.setCamera({ lat: 48.8566, lng: 2.3522, zoom: 13 });
await canvasMap.setMarkers([{ id: 'paris', lat: 48.8566, lng: 2.3522, title: 'Paris' }]);
await canvasMap.setMapType('hybrid');
await canvasMap.generateNearbyPins({ count: 1000, radiusMeters: 3000 });

// Mode B: full 3D vector MKMapView / Google MapView via NativeViewController
const sameLayerMap = new NativeMapSurface(document.getElementById('map-slot')!, {
  mode: 'same-layer',
  lat: 37.7749,
  lng: -122.4194,
  zoom: 12,
});
await sameLayerMap.start();

// Or use the zero-framework custom element:
defineNativeMapCanvasElement();
// <native-map-canvas lat="37.7749" lng="-122.4194" zoom="12" nearby-pins="500"></native-map-canvas>
```

## Build your own map UI

Product teams often want a **fully custom map screen** (brand colors, filters, bottom sheets) while keeping native map performance. This plugin supports that pattern:

1. Call `NativeMap.create({ toBack: true, ... })` so MapKit or Google Maps renders **behind** the Capacitor WebView.
2. Make the WebView and page background **transparent** so the map is visible.
3. Build controls in HTML. Use `data-map-overlay` (or interactive elements) on controls that must receive touches; transparent areas pass gestures to the map.

### Transparent app / page CSS

```css
html.native-map-to-back,
body.native-map-to-back {
  background: transparent !important;
}

:root {
  --ion-background-color: transparent !important;
}

.map-overlay-root {
  position: fixed;
  inset: 0;
  pointer-events: none;
}

.map-overlay-root [data-map-overlay] {
  pointer-events: auto;
}
```

### Full HTML overlay example

```html
<div class="map-overlay-root">
  <header class="hud" data-map-overlay>
    <h1>Nearby stores</h1>
    <button type="button" id="recenter">Recenter</button>
  </header>
  <footer class="sheet" data-map-overlay>
    <p>Pinch and pan on open areas to move the map.</p>
  </footer>
</div>
```

```ts
const map = await NativeMap.create({
  id: 'stores-map',
  toBack: true,
  apiKey: GOOGLE_KEY,
  config: {
    center: { lat: 40.7128, lng: -74.006 },
    zoom: 11,
    width: window.innerWidth,
    height: window.innerHeight,
  },
});

document.getElementById('recenter')?.addEventListener('click', () => {
  map.setCamera({ coordinate: { lat: 40.7128, lng: -74.006 }, zoom: 13, animate: true });
});
```

## Demos for iOS and Android

The videos at the top of this README play these demos. To run them yourself, build the [example app](./example-app) with `VITE_DEMO_TOUR=1` to start the tour on launch, or tap **Demo tour** in the app (iOS and Android only).

The same TypeScript runs on both platforms. iOS draws it with **Apple MapKit** and Android draws it with the **Google Maps SDK**. Each demo shows whether it works on both platforms or only one.

| Demo | iOS | Android |
| --- | :---: | :---: |
| [Store locator with tinted markers](#1-store-locator-with-tinted-markers) | ✅ | ✅ |
| [Delivery route with polylines](#2-delivery-route-with-polylines) | ✅ | ✅ (+ `styleSpans`) |
| [Delivery zones with circles and polygons](#3-delivery-zones-with-circles-and-polygons) | ✅ | ✅ |
| [Clustering thousands of points](#4-clustering-thousands-of-points) | ✅ | ✅ |
| [Drag-a-pin location picker](#5-drag-a-pin-location-picker) | ✅ | ✅ |
| [Show the user's location](#6-show-the-users-location) | ✅ | ✅ |
| [3D camera fly-to tour](#7-3d-camera-fly-to-tour) | ✅ | ✅ |
| [Map type switcher](#8-map-type-switcher) | ✅ (Normal, Satellite, Hybrid) | ✅ (all types) |
| [Load data for the visible area](#9-load-data-for-the-visible-area) | ✅ | ✅ |
| [Traffic layer and zoom limits](#10-traffic-layer-and-zoom-limits) | ✅ | ✅ |
| [Night mode style and tile overlays](#11-android-only-night-mode-style-and-tile-overlays) | ➖ | ✅ |
| [Static thumbnails in a list (lite mode)](#12-android-only-static-thumbnails-in-a-list-lite-mode) | ➖ | ✅ |
| [Platform-aware feature detection](#13-platform-aware-feature-detection) | ✅ | ✅ |

> **TypeScript 6 / custom `types`:** `Circle`, `Polyline`, `Polygon` and `NativeMapConfig` extend the Google Maps typings. TypeScript 6 no longer loads `@types` packages automatically, and neither does an older setup whose `tsconfig.json` sets `types`. In those cases, add `"google.maps"` to `compilerOptions.types`, or fields like `center` and `path` will not type-check.

The snippets below assume an embedded map container such as `<div id="map" style="width: 100%; height: 400px"></div>`. On iOS the `apiKey` is ignored, so you can pass the same options on both platforms.

### 1. Store locator with tinted markers

Add several stores in one call, give each brand its own pin color, then fit the camera to show all of them.

```ts
import { NativeMap, LatLngBounds } from '@capgo/capacitor-native-map';

const stores = [
  { name: 'Downtown', lat: 37.7897, lng: -122.4011, open: true },
  { name: 'Mission', lat: 37.7599, lng: -122.4148, open: true },
  { name: 'Sunset', lat: 37.7531, lng: -122.4945, open: false },
];

const map = await NativeMap.create({
  id: 'store-locator',
  element: document.getElementById('map')!,
  apiKey: GOOGLE_KEY,
  config: { center: { lat: 37.7749, lng: -122.4194 }, zoom: 12 },
});

const markerIds = await map.addMarkers(
  stores.map((store) => ({
    coordinate: { lat: store.lat, lng: store.lng },
    title: store.name,
    snippet: store.open ? 'Open now' : 'Closed',
    // tintColor recolors the default pin (0-255 per channel). Android keeps only the hue,
    // so use saturated colors: a neutral grey becomes red (hue 0), a bluish grey becomes blue.
    tintColor: store.open ? { r: 16, g: 185, b: 129, a: 255 } : { r: 239, g: 68, b: 68, a: 255 },
  })),
);

// Fit every store on screen, with 64px of padding.
const lats = stores.map((s) => s.lat);
const lngs = stores.map((s) => s.lng);
await map.fitBounds(
  new LatLngBounds({
    southwest: { lat: Math.min(...lats), lng: Math.min(...lngs) },
    northeast: { lat: Math.max(...lats), lng: Math.max(...lngs) },
    center: { lat: (Math.min(...lats) + Math.max(...lats)) / 2, lng: (Math.min(...lngs) + Math.max(...lngs)) / 2 },
  }),
  64,
);

await map.setOnMarkerClickListener((marker) => {
  const index = markerIds.indexOf(marker.markerId);
  openBottomSheet(stores[index]); // your own UI
});
```

To use your own pin image, set `iconUrl` (PNG, relative to the web app's public folder or an `https` URL), plus `iconSize` and `iconAnchor`. SVG icons do not work on iOS or Android.

```ts
await map.addMarker({
  coordinate: { lat: 37.7897, lng: -122.4011 },
  iconUrl: 'assets/pins/coffee.png',
  iconSize: { width: 36, height: 48 },
  iconAnchor: { x: 0.5, y: 1 }, // fractions of the icon size: bottom-center touches the coordinate
});
```

### 2. Delivery route with polylines

Draw the planned route, then draw the part the driver has already covered on top of it.

```ts
const route = [
  { lat: 48.8584, lng: 2.2945 }, // Eiffel Tower
  { lat: 48.8606, lng: 2.3376 }, // Louvre
  { lat: 48.853, lng: 2.3499 }, // Notre-Dame
  { lat: 48.8867, lng: 2.3431 }, // Sacré-Cœur
];

// clickable: true is required for polyline taps on Android.
let [plannedId, doneId] = await map.addPolylines([
  { path: route, strokeColor: '#94a3b8', strokeWeight: 6, clickable: true },
  { path: route.slice(0, 2), strokeColor: '#2563eb', strokeWeight: 6, clickable: true },
]);

// Use the returned IDs to know which line was tapped (iOS does not send `tag` back).
await map.setOnPolylineClickListener(({ polylineId }) => {
  console.log(polylineId === doneId ? 'tapped the covered part' : 'tapped the planned route');
});

// Later, when the driver moves on:
await map.removePolylines([doneId]);
[doneId] = await map.addPolylines([
  { path: route.slice(0, 3), strokeColor: '#2563eb', strokeWeight: 6, clickable: true },
]);
```

On **Android** one polyline can have a different color for each segment, using `styleSpans`. Spans need Google's latest map renderer, which the plugin requests and which devices with up-to-date Google Play services use. On the legacy renderer (for example some emulator images), the whole line falls back to `strokeColor`, so always set one:

```ts
await map.addPolylines([
  {
    path: route,
    strokeWeight: 8,
    strokeColor: '#22c55e', // fallback for the legacy renderer
    styleSpans: [
      { color: '#22c55e', segments: 1 }, // traffic is fine
      { color: '#f97316', segments: 1 }, // slow
      { color: '#ef4444', segments: 1 }, // jammed
    ],
  },
]);
```

For flight paths across long distances, set `geodesic: true`. The line then follows the curve of the Earth, on both iOS and Android.

```ts
await map.addPolylines([
  {
    path: [
      { lat: 40.6413, lng: -73.7781 }, // JFK
      { lat: 51.47, lng: -0.4543 }, // LHR
    ],
    geodesic: true,
    strokeColor: '#a855f7',
    strokeWeight: 3,
  },
]);
```

### 3. Delivery zones with circles and polygons

Show a delivery radius around a shop and a neighborhood zone. Keep the IDs returned by `addCircles` and `addPolygons` to know which shape the user tapped. Click events carry `tag` on Android only, so IDs are the way that works on both platforms.

```ts
const [freeDeliveryId] = await map.addCircles([
  {
    center: { lat: 40.7128, lng: -74.006 },
    radius: 1500, // meters
    fillColor: '#3b82f6',
    fillOpacity: 0.15,
    strokeColor: '#2563eb',
    strokeWeight: 2,
    clickable: true,
  },
]);

const [eastVillageId] = await map.addPolygons([
  {
    paths: [
      { lat: 40.7306, lng: -73.9866 },
      { lat: 40.7378, lng: -73.9772 },
      { lat: 40.7285, lng: -73.9712 },
      { lat: 40.7224, lng: -73.9815 },
    ],
    fillColor: '#f59e0b',
    fillOpacity: 0.25,
    strokeColor: '#d97706',
    strokeWeight: 2,
    clickable: true,
  },
]);

const zoneNames: Record<string, string> = {
  [freeDeliveryId]: 'Free delivery',
  [eastVillageId]: 'East Village',
};

await map.setOnCircleClickListener(({ circleId }) => showToast(`Zone: ${zoneNames[circleId]}`));
await map.setOnPolygonClickListener(({ polygonId }) => showToast(`Zone: ${zoneNames[polygonId]}`));
```

### 4. Clustering thousands of points

Turn on clustering before you add a large set of markers. Nearby pins merge into one bubble (MapKit clustering on iOS, the Google Maps utility clusterer on Android).

```ts
await map.enableClustering(3); // group 3 or more nearby markers

const points = Array.from({ length: 2000 }, (_, i) => ({
  coordinate: {
    lat: 37.7749 + (Math.random() - 0.5) * 0.3,
    lng: -122.4194 + (Math.random() - 0.5) * 0.3,
  },
  title: `Scooter #${i + 1}`,
}));
await map.addMarkers(points);

await map.setOnClusterClickListener(({ size, latitude, longitude }) => {
  console.log(`${size} scooters near`, latitude, longitude);
  // Zoom in on the cluster.
  map.setCamera({ coordinate: { lat: latitude, lng: longitude }, zoom: 15, animate: true });
});

// Turn clustering off again later:
await map.disableClustering();
```

### 5. Drag-a-pin location picker

A "set delivery address" screen: the user drags a pin, and you read the final coordinate. You can also drop the pin where the user taps.

```ts
let pinId = await map.addMarker({
  coordinate: { lat: 51.5074, lng: -0.1278 },
  title: 'Deliver here',
  draggable: true, // on iOS: long-press the pin, then drag it
});

await map.setOnMarkerDragStartListener(() => hapticLight());
await map.setOnMarkerDragEndListener(({ latitude, longitude }) => {
  saveAddressCoordinate({ lat: latitude, lng: longitude });
});

// Move the pin to wherever the user taps. Taps are queued so quick double taps
// never leave two pins on the map.
let pinUpdate = Promise.resolve();
await map.setOnMapClickListener(({ latitude, longitude }) => {
  pinUpdate = pinUpdate
    .then(async () => {
      await map.removeMarker(pinId);
      pinId = await map.addMarker({
        coordinate: { lat: latitude, lng: longitude },
        title: 'Deliver here',
        draggable: true,
      });
      saveAddressCoordinate({ lat: latitude, lng: longitude });
    })
    .catch((error) => console.error('could not move the pin', error)); // keep the queue alive
});
```

### 6. Show the user's location

Show the blue "you are here" dot. The plugin asks for location permission when you call `enableCurrentLocation(true)`.

**iOS**: add the usage string to `ios/App/App/Info.plist`:

```xml
<key>NSLocationWhenInUseUsageDescription</key>
<string>We show your position on the map to find stores near you.</string>
```

**Android**: add the permissions to `android/app/src/main/AndroidManifest.xml`:

```xml
<uses-permission android:name="android.permission.ACCESS_COARSE_LOCATION" />
<uses-permission android:name="android.permission.ACCESS_FINE_LOCATION" />
```

```ts
try {
  await map.enableCurrentLocation(true);
} catch {
  showToast('Location permission denied');
}

// Android: Google Maps shows a "my location" button.
await map.setOnMyLocationButtonClickListener(() => console.log('recentering on the user'));

// Both: the user tapped their own location dot.
await map.setOnMyLocationClickListener(({ latitude, longitude }) => {
  console.log('you are at', latitude, longitude);
});
```

### 7. 3D camera fly-to tour

Tilt the camera to 45°, rotate it, and move from one landmark to the next. On iOS, MapKit shows 3D buildings in cities that support them.

```ts
const tour = [
  { name: 'Golden Gate', coordinate: { lat: 37.8199, lng: -122.4783 }, bearing: 30 },
  { name: 'Alcatraz', coordinate: { lat: 37.8267, lng: -122.423 }, bearing: 120 },
  { name: 'Salesforce Tower', coordinate: { lat: 37.7897, lng: -122.3972 }, bearing: 220 },
];

for (const stop of tour) {
  await map.setCamera({
    coordinate: stop.coordinate,
    zoom: 16,
    angle: 45, // tilt: 0 or 45
    bearing: stop.bearing, // degrees clockwise from north
    animate: true,
  });
  await new Promise((resolve) => setTimeout(resolve, 3000));
}

// Go back to a flat, north-up view.
await map.setCamera({ angle: 0, bearing: 0, animate: true });
```

### 8. Map type switcher

```ts
import { Capacitor } from '@capacitor/core';
import { MapType } from '@capgo/capacitor-native-map';

// MapKit has no terrain map and no "None" map type, so only show these options on Android.
const types =
  Capacitor.getPlatform() === 'android'
    ? [MapType.Normal, MapType.Satellite, MapType.Hybrid, MapType.Terrain, MapType.None]
    : [MapType.Normal, MapType.Satellite, MapType.Hybrid];

let current = 0;
document.getElementById('layers')!.addEventListener('click', async () => {
  current = (current + 1) % types.length;
  await map.setMapType(types[current]);
  console.log('map type is now', await map.getMapType());
});
```

### 9. Load data for the visible area

Fetch only the points that are on screen. Wait until the user stops moving the map, then use the camera bounds to query your API.

```ts
let visibleIds: string[] = [];
let latestRequest = 0;

await map.setOnCameraMoveStartedListener(({ isGesture }) => {
  if (isGesture) hideSearchThisAreaButton();
});

await map.setOnCameraIdleListener(async ({ bounds, zoom }) => {
  const requestId = ++latestRequest;
  if (zoom < 11) {
    // Too far out: clear the old markers and skip the query.
    if (visibleIds.length) await map.removeMarkers(visibleIds);
    visibleIds = [];
    return;
  }
  const { southwest, northeast } = bounds;
  const places = await fetch(
    `/api/places?sw=${southwest.lat},${southwest.lng}&ne=${northeast.lat},${northeast.lng}`,
  ).then((r) => r.json());

  // The user moved again while this request was loading: drop the stale result.
  if (requestId !== latestRequest) return;

  if (visibleIds.length) await map.removeMarkers(visibleIds);
  visibleIds = await map.addMarkers(
    places.map((p: { lat: number; lng: number; name: string }) => ({
      coordinate: { lat: p.lat, lng: p.lng },
      title: p.name,
    })),
  );
});

// Check one coordinate against the current viewport:
const bounds = await map.getMapBounds();
const isVisible = await bounds.contains({ lat: 37.7749, lng: -122.4194 });
```

### 10. Traffic layer and zoom limits

Turn on live traffic, keep the zoom inside a set range, and leave room for your own HTML header and bottom sheet with `setPadding`. The map's logo and controls move inside the padding.

```ts
const map = await NativeMap.create({
  id: 'fleet-map',
  element: document.getElementById('map')!,
  apiKey: GOOGLE_KEY,
  config: {
    center: { lat: 34.0522, lng: -118.2437 },
    zoom: 12,
    minZoom: 9, // can't zoom out past the metro area
    maxZoom: 18,
  },
});

await map.enableTrafficLayer(true);
await map.setPadding({ top: 80, left: 0, right: 0, bottom: 240 });
```

### 11. Android only: night mode style and tile overlays

Google Maps on Android accepts [JSON map styles](https://mapstyle.withgoogle.com/) through `config.styles`, or a cloud style through `config.androidMapId`. MapKit on iOS follows the system light and dark mode by itself.

```ts
const nightStyle = [
  { elementType: 'geometry', stylers: [{ color: '#242f3e' }] },
  { elementType: 'labels.text.fill', stylers: [{ color: '#746855' }] },
  { elementType: 'labels.text.stroke', stylers: [{ color: '#242f3e' }] },
  { featureType: 'road', elementType: 'geometry', stylers: [{ color: '#38414e' }] },
  { featureType: 'water', elementType: 'geometry', stylers: [{ color: '#17263c' }] },
];

const map = await NativeMap.create({
  id: 'night-map',
  element: document.getElementById('map')!,
  apiKey: GOOGLE_KEY,
  config: {
    center: { lat: 52.52, lng: 13.405 },
    zoom: 12,
    styles: nightStyle, // Android + web
    // androidMapId: 'YOUR_CLOUD_MAP_ID', // or a style made in Google Cloud
  },
});
```

Tile overlays draw your own raster tiles (weather radar, heatmaps, historic maps) on top of the base map. Android and web support them. On iOS the call fails with `UNAVAILABLE`.

```ts
const overlayId = await map.addTileOverlay({
  url: 'https://tile.openstreetmap.org/{z}/{x}/{y}.png',
  opacity: 0.6,
  zIndex: 1,
});

await map.removeTileOverlay(overlayId);
```

### 12. Android only: static thumbnails in a list (lite mode)

When a list shows many small maps (order history, saved places), use `androidLiteMode`. Each map then renders as a light bitmap instead of a full interactive map. iOS ignores this option.

```ts
for (const order of orders) {
  await NativeMap.create({
    id: `order-${order.id}`,
    element: document.getElementById(`order-map-${order.id}`)!,
    apiKey: GOOGLE_KEY,
    config: {
      center: order.dropoff,
      zoom: 15,
      androidLiteMode: true,
    },
  });
}
```

### 13. Platform-aware feature detection

Keep one code path, and only turn on the extras where the platform supports them.

```ts
import { Capacitor } from '@capacitor/core';

const platform = Capacitor.getPlatform(); // 'ios' | 'android' | 'web'

if (platform === 'android' || platform === 'web') {
  await map.addTileOverlay({ url: 'https://tiles.example.com/radar/{z}/{x}/{y}.png', opacity: 0.5 });
}

if (platform === 'android') {
  await map.enableIndoorMaps(true); // Google indoor floor plans
  await map.setMapType(MapType.Terrain);
}

// These work on every platform:
await map.enableTrafficLayer(true);
await map.enableClustering();
```

| Capability | iOS (MapKit) | Android (Google Maps) |
| --- | --- | --- |
| API key | Not needed | `GOOGLE_MAPS_API_KEY` |
| Markers, clustering, drag | ✅ | ✅ |
| Marker `tintColor` | Full color | Hue only (a neutral grey becomes red) |
| Polylines, polygons, circles | ✅ | ✅ |
| Polyline `styleSpans` | ➖ (uses `strokeColor`) | ✅ |
| `tag` in shape click events | ➖ (use returned IDs) | ✅ |
| Map types | Normal, Satellite, Hybrid | Normal, Satellite, Hybrid, Terrain, None |
| Traffic layer | ✅ | ✅ |
| Indoor maps | ➖ (no-op) | ✅ |
| Tile overlays | ➖ (rejects with `UNAVAILABLE`) | ✅ |
| JSON `styles` / map ID | ➖ (follows system dark mode) | ✅ `styles` / `androidMapId` |
| Lite mode | ➖ | ✅ `androidLiteMode` |
| My-location button event | ➖ | ✅ |

## Example app

```bash
cd example-app
bun install
bun run build
bunx cap sync
```

Set `VITE_GOOGLE_MAPS_API_KEY` in `example-app/.env` for the web dev server. Android native builds use `GOOGLE_MAPS_API_KEY` for the Gradle manifest variable (see `example-app/android/app/build.gradle`). iOS uses MapKit without a Google key.

Credits: portions adapted from [katamalabs/capacitor-plugin-apple-maps](https://github.com/katamalabs/capacitor-plugin-apple-maps) and [ionic-team/capacitor-google-maps](https://github.com/ionic-team/capacitor-google-maps) (both MIT).

## API

<docgen-index>
<docgen-api>
<!--Update the source file JSDoc comments and rerun docgen to update the docs below-->

### create(...)

```typescript
create(options: CreateMapArgs) => Promise<void>
```

| Param         | Type                                                    |
| ------------- | ------------------------------------------------------- |
| **`options`** | <code><a href="#createmapargs">CreateMapArgs</a></code> |

--------------------


### enableTouch(...)

```typescript
enableTouch(args: { id: string; }) => Promise<void>
```

| Param      | Type                         |
| ---------- | ---------------------------- |
| **`args`** | <code>{ id: string; }</code> |

--------------------


### disableTouch(...)

```typescript
disableTouch(args: { id: string; }) => Promise<void>
```

| Param      | Type                         |
| ---------- | ---------------------------- |
| **`args`** | <code>{ id: string; }</code> |

--------------------


### addTileOverlay(...)

```typescript
addTileOverlay(args: AddTileOverlayArgs) => Promise<{ id: string; }>
```

| Param      | Type                                                              |
| ---------- | ----------------------------------------------------------------- |
| **`args`** | <code><a href="#addtileoverlayargs">AddTileOverlayArgs</a></code> |

**Returns:** <code>Promise&lt;{ id: string; }&gt;</code>

--------------------


### removeTileOverlay(...)

```typescript
removeTileOverlay(args: RemoveTileOverlayArgs) => Promise<void>
```

| Param      | Type                                                                    |
| ---------- | ----------------------------------------------------------------------- |
| **`args`** | <code><a href="#removetileoverlayargs">RemoveTileOverlayArgs</a></code> |

--------------------


### addMarker(...)

```typescript
addMarker(args: AddMarkerArgs) => Promise<{ id: string; }>
```

| Param      | Type                                                    |
| ---------- | ------------------------------------------------------- |
| **`args`** | <code><a href="#addmarkerargs">AddMarkerArgs</a></code> |

**Returns:** <code>Promise&lt;{ id: string; }&gt;</code>

--------------------


### addMarkers(...)

```typescript
addMarkers(args: AddMarkersArgs) => Promise<{ ids: string[]; }>
```

| Param      | Type                                                      |
| ---------- | --------------------------------------------------------- |
| **`args`** | <code><a href="#addmarkersargs">AddMarkersArgs</a></code> |

**Returns:** <code>Promise&lt;{ ids: string[]; }&gt;</code>

--------------------


### removeMarker(...)

```typescript
removeMarker(args: RemoveMarkerArgs) => Promise<void>
```

| Param      | Type                                                          |
| ---------- | ------------------------------------------------------------- |
| **`args`** | <code><a href="#removemarkerargs">RemoveMarkerArgs</a></code> |

--------------------


### removeMarkers(...)

```typescript
removeMarkers(args: RemoveMarkersArgs) => Promise<void>
```

| Param      | Type                                                            |
| ---------- | --------------------------------------------------------------- |
| **`args`** | <code><a href="#removemarkersargs">RemoveMarkersArgs</a></code> |

--------------------


### addPolygons(...)

```typescript
addPolygons(args: AddPolygonsArgs) => Promise<{ ids: string[]; }>
```

| Param      | Type                                                        |
| ---------- | ----------------------------------------------------------- |
| **`args`** | <code><a href="#addpolygonsargs">AddPolygonsArgs</a></code> |

**Returns:** <code>Promise&lt;{ ids: string[]; }&gt;</code>

--------------------


### removePolygons(...)

```typescript
removePolygons(args: RemovePolygonsArgs) => Promise<void>
```

| Param      | Type                                                              |
| ---------- | ----------------------------------------------------------------- |
| **`args`** | <code><a href="#removepolygonsargs">RemovePolygonsArgs</a></code> |

--------------------


### addCircles(...)

```typescript
addCircles(args: AddCirclesArgs) => Promise<{ ids: string[]; }>
```

| Param      | Type                                                      |
| ---------- | --------------------------------------------------------- |
| **`args`** | <code><a href="#addcirclesargs">AddCirclesArgs</a></code> |

**Returns:** <code>Promise&lt;{ ids: string[]; }&gt;</code>

--------------------


### removeCircles(...)

```typescript
removeCircles(args: RemoveCirclesArgs) => Promise<void>
```

| Param      | Type                                                            |
| ---------- | --------------------------------------------------------------- |
| **`args`** | <code><a href="#removecirclesargs">RemoveCirclesArgs</a></code> |

--------------------


### addPolylines(...)

```typescript
addPolylines(args: AddPolylinesArgs) => Promise<{ ids: string[]; }>
```

| Param      | Type                                                          |
| ---------- | ------------------------------------------------------------- |
| **`args`** | <code><a href="#addpolylinesargs">AddPolylinesArgs</a></code> |

**Returns:** <code>Promise&lt;{ ids: string[]; }&gt;</code>

--------------------


### removePolylines(...)

```typescript
removePolylines(args: RemovePolylinesArgs) => Promise<void>
```

| Param      | Type                                                                |
| ---------- | ------------------------------------------------------------------- |
| **`args`** | <code><a href="#removepolylinesargs">RemovePolylinesArgs</a></code> |

--------------------


### enableClustering(...)

```typescript
enableClustering(args: EnableClusteringArgs) => Promise<void>
```

| Param      | Type                                                                  |
| ---------- | --------------------------------------------------------------------- |
| **`args`** | <code><a href="#enableclusteringargs">EnableClusteringArgs</a></code> |

--------------------


### disableClustering(...)

```typescript
disableClustering(args: { id: string; }) => Promise<void>
```

| Param      | Type                         |
| ---------- | ---------------------------- |
| **`args`** | <code>{ id: string; }</code> |

--------------------


### destroy(...)

```typescript
destroy(args: DestroyMapArgs) => Promise<void>
```

| Param      | Type                                                      |
| ---------- | --------------------------------------------------------- |
| **`args`** | <code><a href="#destroymapargs">DestroyMapArgs</a></code> |

--------------------


### setCamera(...)

```typescript
setCamera(args: CameraArgs) => Promise<void>
```

| Param      | Type                                              |
| ---------- | ------------------------------------------------- |
| **`args`** | <code><a href="#cameraargs">CameraArgs</a></code> |

--------------------


### getMapType(...)

```typescript
getMapType(args: { id: string; }) => Promise<{ type: string; }>
```

| Param      | Type                         |
| ---------- | ---------------------------- |
| **`args`** | <code>{ id: string; }</code> |

**Returns:** <code>Promise&lt;{ type: string; }&gt;</code>

--------------------


### setMapType(...)

```typescript
setMapType(args: MapTypeArgs) => Promise<void>
```

| Param      | Type                                                |
| ---------- | --------------------------------------------------- |
| **`args`** | <code><a href="#maptypeargs">MapTypeArgs</a></code> |

--------------------


### enableIndoorMaps(...)

```typescript
enableIndoorMaps(args: IndoorMapArgs) => Promise<void>
```

| Param      | Type                                                    |
| ---------- | ------------------------------------------------------- |
| **`args`** | <code><a href="#indoormapargs">IndoorMapArgs</a></code> |

--------------------


### enableTrafficLayer(...)

```typescript
enableTrafficLayer(args: TrafficLayerArgs) => Promise<void>
```

| Param      | Type                                                          |
| ---------- | ------------------------------------------------------------- |
| **`args`** | <code><a href="#trafficlayerargs">TrafficLayerArgs</a></code> |

--------------------


### enableAccessibilityElements(...)

```typescript
enableAccessibilityElements(args: AccElementsArgs) => Promise<void>
```

| Param      | Type                                                        |
| ---------- | ----------------------------------------------------------- |
| **`args`** | <code><a href="#accelementsargs">AccElementsArgs</a></code> |

--------------------


### enableCurrentLocation(...)

```typescript
enableCurrentLocation(args: CurrentLocArgs) => Promise<void>
```

| Param      | Type                                                      |
| ---------- | --------------------------------------------------------- |
| **`args`** | <code><a href="#currentlocargs">CurrentLocArgs</a></code> |

--------------------


### setPadding(...)

```typescript
setPadding(args: PaddingArgs) => Promise<void>
```

| Param      | Type                                                |
| ---------- | --------------------------------------------------- |
| **`args`** | <code><a href="#paddingargs">PaddingArgs</a></code> |

--------------------


### onScroll(...)

```typescript
onScroll(args: MapBoundsArgs) => Promise<void>
```

| Param      | Type                                                    |
| ---------- | ------------------------------------------------------- |
| **`args`** | <code><a href="#mapboundsargs">MapBoundsArgs</a></code> |

--------------------


### onResize(...)

```typescript
onResize(args: MapBoundsArgs) => Promise<void>
```

| Param      | Type                                                    |
| ---------- | ------------------------------------------------------- |
| **`args`** | <code><a href="#mapboundsargs">MapBoundsArgs</a></code> |

--------------------


### onDisplay(...)

```typescript
onDisplay(args: MapBoundsArgs) => Promise<void>
```

| Param      | Type                                                    |
| ---------- | ------------------------------------------------------- |
| **`args`** | <code><a href="#mapboundsargs">MapBoundsArgs</a></code> |

--------------------


### dispatchMapEvent(...)

```typescript
dispatchMapEvent(args: { id: string; focus: boolean; }) => Promise<void>
```

| Param      | Type                                         |
| ---------- | -------------------------------------------- |
| **`args`** | <code>{ id: string; focus: boolean; }</code> |

--------------------


### getMapBounds(...)

```typescript
getMapBounds(args: { id: string; }) => Promise<LatLngBounds>
```

| Param      | Type                         |
| ---------- | ---------------------------- |
| **`args`** | <code>{ id: string; }</code> |

**Returns:** <code>Promise&lt;LatLngBounds&gt;</code>

--------------------


### fitBounds(...)

```typescript
fitBounds(args: FitBoundsArgs) => Promise<void>
```

| Param      | Type                                                    |
| ---------- | ------------------------------------------------------- |
| **`args`** | <code><a href="#fitboundsargs">FitBoundsArgs</a></code> |

--------------------


### mapBoundsContains(...)

```typescript
mapBoundsContains(args: MapBoundsContainsArgs) => Promise<{ contains: boolean; }>
```

| Param      | Type                                                                    |
| ---------- | ----------------------------------------------------------------------- |
| **`args`** | <code><a href="#mapboundscontainsargs">MapBoundsContainsArgs</a></code> |

**Returns:** <code>Promise&lt;{ contains: boolean; }&gt;</code>

--------------------


### mapBoundsExtend(...)

```typescript
mapBoundsExtend(args: MapBoundsExtendArgs) => Promise<{ bounds: LatLngBounds; }>
```

| Param      | Type                                                                    |
| ---------- | ----------------------------------------------------------------------- |
| **`args`** | <code><a href="#mapboundscontainsargs">MapBoundsContainsArgs</a></code> |

**Returns:** <code>Promise&lt;{ bounds: LatLngBounds; }&gt;</code>

--------------------


### updateLayout(...)

```typescript
updateLayout(args: MapLayoutArgs) => Promise<void>
```

Updates the native map position and size without recreating the map.
Useful with `toBack` mode to resize or reposition the map layer.

| Param      | Type                                                    |
| ---------- | ------------------------------------------------------- |
| **`args`** | <code><a href="#maplayoutargs">MapLayoutArgs</a></code> |

--------------------


### show(...)

```typescript
show(args: { id: string; }) => Promise<void>
```

Shows a map that was hidden with {@link NativeMapPlugin.hide}.

| Param      | Type                         |
| ---------- | ---------------------------- |
| **`args`** | <code>{ id: string; }</code> |

--------------------


### hide(...)

```typescript
hide(args: { id: string; }) => Promise<void>
```

Hides the native map view while keeping the instance alive.

| Param      | Type                         |
| ---------- | ---------------------------- |
| **`args`** | <code>{ id: string; }</code> |

--------------------


### Interfaces


#### CreateMapArgs

An interface containing the options used when creating a map.

| Prop              | Type                                                        | Description                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                         | Default            |
| ----------------- | ----------------------------------------------------------- | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- | ------------------ |
| **`id`**          | <code>string</code>                                         | A unique identifier for the map instance.                                                                                                                                                                                                                                                                                                                                                                                                                                                                           |                    |
| **`apiKey`**      | <code>string</code>                                         | Google Maps API key. Required on web. On Android, also set `com.google.android.geo.API_KEY` in the app manifest. Not used on iOS (MapKit).                                                                                                                                                                                                                                                                                                                                                                          |                    |
| **`config`**      | <code><a href="#nativemapconfig">NativeMapConfig</a></code> | The initial configuration settings for the map.                                                                                                                                                                                                                                                                                                                                                                                                                                                                     |                    |
| **`element`**     | <code>HTMLElement</code>                                    | The DOM element that determines size and positioning for embedded maps. Optional when `toBack` is `true` (defaults to `document.body`).                                                                                                                                                                                                                                                                                                                                                                             |                    |
| **`forceCreate`** | <code>boolean</code>                                        | Destroy and re-create the map instance if a map with the supplied id already exists                                                                                                                                                                                                                                                                                                                                                                                                                                 | <code>false</code> |
| **`region`**      | <code>string</code>                                         | The region parameter alters your application to serve different map tiles or bias the application (such as biasing geocoding results towards the region). Only available for web.                                                                                                                                                                                                                                                                                                                                   |                    |
| **`language`**    | <code>string</code>                                         | The language parameter affects the names of controls, copyright notices, driving directions, and control labels, as well as the responses to service requests. Only available for web.                                                                                                                                                                                                                                                                                                                              |                    |
| **`toBack`**      | <code>boolean</code>                                        | When `true`, renders the native map behind a transparent WebView so your HTML UI can sit on top. Touches on transparent web areas pass through to the map, including multi-touch gestures (pinch zoom, rotate, two-finger tilt, pan). Touches on interactive HTML elements stay in the WebView. On native platforms, set `config.x`, `config.y`, `config.width`, and `config.height` for position and size (defaults to the viewport when omitted). Use {@link NativeMap.updateLayout} to change layout at runtime. | <code>false</code> |


#### NativeMapConfig

For web, all the javascript Google Maps options are available as
NativeMapConfig extends google.maps.MapOptions.
For iOS and Android only the config options declared on <a href="#nativemapconfig">NativeMapConfig</a> are available.

| Prop                   | Type                                      | Description                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                   | Default            | Since |
| ---------------------- | ----------------------------------------- | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- | ------------------ | ----- |
| **`width`**            | <code>number</code>                       | Override width for native map.                                                                                                                                                                                                                                                                                                                                                                                                                                                                                |                    |       |
| **`height`**           | <code>number</code>                       | Override height for native map.                                                                                                                                                                                                                                                                                                                                                                                                                                                                               |                    |       |
| **`x`**                | <code>number</code>                       | Override absolute x coordinate position for native map.                                                                                                                                                                                                                                                                                                                                                                                                                                                       |                    |       |
| **`y`**                | <code>number</code>                       | Override absolute y coordinate position for native map.                                                                                                                                                                                                                                                                                                                                                                                                                                                       |                    |       |
| **`center`**           | <code><a href="#latlng">LatLng</a></code> | Default location on the Earth towards which the camera points.                                                                                                                                                                                                                                                                                                                                                                                                                                                |                    |       |
| **`zoom`**             | <code>number</code>                       | Sets the zoom of the map.                                                                                                                                                                                                                                                                                                                                                                                                                                                                                     |                    |       |
| **`androidLiteMode`**  | <code>boolean</code>                      | Enables image-based lite mode on Android.                                                                                                                                                                                                                                                                                                                                                                                                                                                                     | <code>false</code> |       |
| **`devicePixelRatio`** | <code>number</code>                       | Override pixel ratio for native map.                                                                                                                                                                                                                                                                                                                                                                                                                                                                          |                    |       |
| **`styles`**           | <code>MapTypeStyle[] \| null</code>       | Styles to apply to each of the default map types. Note that for satellite, hybrid and terrain modes, these styles will only apply to labels and geometry.                                                                                                                                                                                                                                                                                                                                                     |                    | 4.3.0 |
| **`mapId`**            | <code>string</code>                       | A map id associated with a specific map style or feature. [Use Map IDs](https://developers.google.com/maps/documentation/get-map-id) Only for Web.                                                                                                                                                                                                                                                                                                                                                            |                    | 5.4.0 |
| **`androidMapId`**     | <code>string</code>                       | A map id associated with a specific map style or feature. [Use Map IDs](https://developers.google.com/maps/documentation/get-map-id) Only for Android.                                                                                                                                                                                                                                                                                                                                                        |                    | 5.4.0 |
| **`iOSMapId`**         | <code>string</code>                       | A map id associated with a specific map style or feature. [Use Map IDs](https://developers.google.com/maps/documentation/get-map-id) Only for iOS.                                                                                                                                                                                                                                                                                                                                                            |                    | 5.4.0 |
| **`maxZoom`**          | <code>number \| null</code>               | The maximum zoom level which will be displayed on the map. If omitted, or set to &lt;code&gt;null&lt;/code&gt;, the maximum zoom from the current map type is used instead. Valid zoom values are numbers from zero up to the supported &lt;a href="https://developers.google.com/maps/documentation/javascript/maxzoom"&gt;maximum zoom level&lt;/a&gt;.                                                                                                                                                     |                    |       |
| **`minZoom`**          | <code>number \| null</code>               | NativeMapSurface canvas mode on iOS has a separate, size-dependent minimum zoom that keeps each MapKit snapshot within half the world on both axes. The minimum zoom level which will be displayed on the map. If omitted, or set to &lt;code&gt;null&lt;/code&gt;, the minimum zoom from the current map type is used instead. Valid zoom values are numbers from zero up to the supported &lt;a href="https://developers.google.com/maps/documentation/javascript/maxzoom"&gt;maximum zoom level&lt;/a&gt;. |                    |       |
| **`mapTypeId`**        | <code>string \| null</code>               | The initial Map mapTypeId. Defaults to &lt;code&gt;ROADMAP&lt;/code&gt;.                                                                                                                                                                                                                                                                                                                                                                                                                                      |                    |       |
| **`heading`**          | <code>number \| null</code>               | The heading for aerial imagery in degrees measured clockwise from cardinal direction North. Headings are snapped to the nearest available angle for which imagery is available.                                                                                                                                                                                                                                                                                                                               |                    |       |
| **`restriction`**      | <code>MapRestriction \| null</code>       | Defines a boundary that restricts the area of the map accessible to users. When set, a user can only pan and zoom while the camera view stays inside the limits of the boundary.                                                                                                                                                                                                                                                                                                                              |                    |       |


#### LatLng

An interface representing a pair of latitude and longitude coordinates.

| Prop      | Type                | Description                                                               |
| --------- | ------------------- | ------------------------------------------------------------------------- |
| **`lat`** | <code>number</code> | Coordinate latitude, in degrees. This value is in the range [-90, 90].    |
| **`lng`** | <code>number</code> | Coordinate longitude, in degrees. This value is in the range [-180, 180]. |


#### AddTileOverlayArgs

| Prop              | Type                                                |
| ----------------- | --------------------------------------------------- |
| **`id`**          | <code>string</code>                                 |
| **`tileOverlay`** | <code><a href="#tileoverlay">TileOverlay</a></code> |


#### TileOverlay

A tile overlay is an image placed on top of your map at a specific zoom level. Supported on Android and web only.

| Prop          | Type                 | Description                                                                                                                                                   | Default                |
| ------------- | -------------------- | ------------------------------------------------------------------------------------------------------------------------------------------------------------- | ---------------------- |
| **`url`**     | <code>string</code>  | A string representing the tile url. Should contain `{x}`, `{y}` and `{z}` so they can be replaced with actual values for x, y and zoom. Android and web only. |                        |
| **`opacity`** | <code>number</code>  | The opacity of the tile overlay, between 0 (completely transparent) and 1 inclusive. Available on iOS, Android and Web                                        | <code>undefined</code> |
| **`visible`** | <code>boolean</code> | Controls whether this tile overlay should be visible. Available only on Android                                                                               | <code>undefined</code> |
| **`zIndex`**  | <code>number</code>  | The zIndex of the tile overlay. Available on iOS and Android                                                                                                  | <code>undefined</code> |


#### RemoveTileOverlayArgs

| Prop                | Type                |
| ------------------- | ------------------- |
| **`id`**            | <code>string</code> |
| **`tileOverlayId`** | <code>string</code> |


#### AddMarkerArgs

| Prop         | Type                                      |
| ------------ | ----------------------------------------- |
| **`id`**     | <code>string</code>                       |
| **`marker`** | <code><a href="#marker">Marker</a></code> |


#### Marker

A marker is an icon placed at a particular point on the map's surface.

| Prop             | Type                                                         | Description                                                                                                                                                                               | Default            | Since |
| ---------------- | ------------------------------------------------------------ | ----------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- | ------------------ | ----- |
| **`coordinate`** | <code><a href="#latlng">LatLng</a></code>                    | <a href="#marker">Marker</a> position                                                                                                                                                     |                    |       |
| **`opacity`**    | <code>number</code>                                          | Sets the opacity of the marker, between 0 (completely transparent) and 1 inclusive.                                                                                                       | <code>1</code>     |       |
| **`title`**      | <code>string</code>                                          | Title, a short description of the overlay.                                                                                                                                                |                    |       |
| **`snippet`**    | <code>string</code>                                          | Snippet text, shown beneath the title in the info window when selected.                                                                                                                   |                    |       |
| **`isFlat`**     | <code>boolean</code>                                         | Controls whether this marker should be flat against the Earth's surface or a billboard facing the camera.                                                                                 | <code>false</code> |       |
| **`iconUrl`**    | <code>string</code>                                          | Path to a marker icon to render. It can be relative to the web app public directory, or a https url of a remote marker icon. **SVGs are not supported on native platforms.**              |                    | 4.2.0 |
| **`iconSize`**   | <code><a href="#size">Size</a></code>                        | Controls the scaled size of the marker image set in `iconUrl`.                                                                                                                            |                    | 4.2.0 |
| **`iconOrigin`** | <code><a href="#point">Point</a></code>                      | The position of the image within a sprite, if any. By default, the origin is located at the top left corner of the image .                                                                |                    | 4.2.0 |
| **`iconAnchor`** | <code><a href="#point">Point</a></code>                      | The position at which to anchor an image in correspondence to the location of the marker on the map. By default, the anchor is located along the center point of the bottom of the image. |                    | 4.2.0 |
| **`tintColor`**  | <code>{ r: number; g: number; b: number; a: number; }</code> | Customizes the color of the default marker image. Each value must be between 0 and 255. Only for iOS and Android.                                                                         |                    | 4.2.0 |
| **`draggable`**  | <code>boolean</code>                                         | Controls whether this marker can be dragged interactively                                                                                                                                 | <code>false</code> |       |
| **`zIndex`**     | <code>number</code>                                          | Specifies the stack order of this marker, relative to other markers on the map. A marker with a high z-index is drawn on top of markers with lower z-indexes                              | <code>0</code>     |       |


#### Size

Width and height in pixels.

| Prop         | Type                |
| ------------ | ------------------- |
| **`width`**  | <code>number</code> |
| **`height`** | <code>number</code> |


#### Point

<a href="#point">Point</a> geometry object.
https://tools.ietf.org/html/rfc7946#section-3.1.2

| Prop              | Type                                          | Description                           |
| ----------------- | --------------------------------------------- | ------------------------------------- |
| **`type`**        | <code>'<a href="#point">Point</a>'</code>     | Specifies the type of GeoJSON object. |
| **`coordinates`** | <code><a href="#position">Position</a></code> |                                       |


#### Position

| Prop         | Type                | Description |
| ------------ | ------------------- | ----------- |
| **`line`**   | <code>number</code> | &gt;= 1     |
| **`column`** | <code>number</code> | &gt;= 0     |


#### AddMarkersArgs

| Prop          | Type                  |
| ------------- | --------------------- |
| **`id`**      | <code>string</code>   |
| **`markers`** | <code>Marker[]</code> |


#### RemoveMarkerArgs

| Prop           | Type                |
| -------------- | ------------------- |
| **`id`**       | <code>string</code> |
| **`markerId`** | <code>string</code> |


#### RemoveMarkersArgs

| Prop            | Type                  |
| --------------- | --------------------- |
| **`id`**        | <code>string</code>   |
| **`markerIds`** | <code>string[]</code> |


#### AddPolygonsArgs

| Prop           | Type                   |
| -------------- | ---------------------- |
| **`id`**       | <code>string</code>    |
| **`polygons`** | <code>Polygon[]</code> |


#### Polygon

<a href="#polygon">Polygon</a> geometry object.
https://tools.ietf.org/html/rfc7946#section-3.1.6

| Prop              | Type                                          | Description                           |
| ----------------- | --------------------------------------------- | ------------------------------------- |
| **`type`**        | <code>'<a href="#polygon">Polygon</a>'</code> | Specifies the type of GeoJSON object. |
| **`coordinates`** | <code>Position[][]</code>                     |                                       |


#### RemovePolygonsArgs

| Prop             | Type                  |
| ---------------- | --------------------- |
| **`id`**         | <code>string</code>   |
| **`polygonIds`** | <code>string[]</code> |


#### AddCirclesArgs

| Prop          | Type                  |
| ------------- | --------------------- |
| **`id`**      | <code>string</code>   |
| **`circles`** | <code>Circle[]</code> |


#### Circle

For web, all the javascript <a href="#circle">Circle</a> options are available as
Circle extends google.maps.CircleOptions.
For iOS and Android only the config options declared on <a href="#circle">Circle</a> are available.

| Prop               | Type                 | Description                                                                                                                                                                            |
| ------------------ | -------------------- | -------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| **`fillColor`**    | <code>string</code>  | The fill color. All CSS3 colors are supported except for extended named colors.                                                                                                        |
| **`fillOpacity`**  | <code>number</code>  | The fill opacity between 0.0 and 1.0.                                                                                                                                                  |
| **`strokeColor`**  | <code>string</code>  | The stroke color. All CSS3 colors are supported except for extended named colors.                                                                                                      |
| **`strokeWeight`** | <code>number</code>  | The stroke width in pixels.                                                                                                                                                            |
| **`geodesic`**     | <code>boolean</code> |                                                                                                                                                                                        |
| **`clickable`**    | <code>boolean</code> | Indicates whether this &lt;code&gt;<a href="#circle">Circle</a>&lt;/code&gt; handles mouse events.                                                                                     |
| **`title`**        | <code>string</code>  | Title, a short description of the overlay. Some overlays, such as markers, will display the title on the map. The title is also the default accessibility text. Only available on iOS. |
| **`tag`**          | <code>string</code>  |                                                                                                                                                                                        |


#### RemoveCirclesArgs

| Prop            | Type                  |
| --------------- | --------------------- |
| **`id`**        | <code>string</code>   |
| **`circleIds`** | <code>string[]</code> |


#### AddPolylinesArgs

| Prop            | Type                    |
| --------------- | ----------------------- |
| **`id`**        | <code>string</code>     |
| **`polylines`** | <code>Polyline[]</code> |


#### Polyline

For web, all the javascript <a href="#polyline">Polyline</a> options are available as
Polyline extends google.maps.PolylineOptions.
For iOS and Android only the config options declared on <a href="#polyline">Polyline</a> are available.

| Prop                | Type                     | Description                                                                                                                                                                                                                                                                                                                                                                                    |
| ------------------- | ------------------------ | ---------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| **`strokeColor`**   | <code>string</code>      | The stroke color. All CSS3 colors are supported except for extended named colors.                                                                                                                                                                                                                                                                                                              |
| **`strokeOpacity`** | <code>number</code>      | The stroke opacity between 0.0 and 1.0.                                                                                                                                                                                                                                                                                                                                                        |
| **`strokeWeight`**  | <code>number</code>      | The stroke width in pixels.                                                                                                                                                                                                                                                                                                                                                                    |
| **`geodesic`**      | <code>boolean</code>     | When &lt;code&gt;true&lt;/code&gt;, edges of the polygon are interpreted as geodesic and will follow the curvature of the Earth. When &lt;code&gt;false&lt;/code&gt;, edges of the polygon are rendered as straight lines in screen space. Note that the shape of a geodesic polygon may appear to change when dragged, as the dimensions are maintained relative to the surface of the earth. |
| **`clickable`**     | <code>boolean</code>     | Indicates whether this &lt;code&gt;<a href="#polyline">Polyline</a>&lt;/code&gt; handles mouse events.                                                                                                                                                                                                                                                                                         |
| **`tag`**           | <code>string</code>      |                                                                                                                                                                                                                                                                                                                                                                                                |
| **`styleSpans`**    | <code>StyleSpan[]</code> | Used to specify the color of one or more segments of a polyline. The styleSpans property is an array of <a href="#stylespan">StyleSpan</a> objects. Setting the spans property is the preferred way to change the color of a polyline. Only on iOS and Android.                                                                                                                                |


#### StyleSpan

Describes the style for some region of a polyline.

| Prop           | Type                | Description                                                                       |
| -------------- | ------------------- | --------------------------------------------------------------------------------- |
| **`color`**    | <code>string</code> | The stroke color. All CSS3 colors are supported except for extended named colors. |
| **`segments`** | <code>number</code> | The length of this span in number of segments.                                    |


#### RemovePolylinesArgs

| Prop              | Type                  |
| ----------------- | --------------------- |
| **`id`**          | <code>string</code>   |
| **`polylineIds`** | <code>string[]</code> |


#### EnableClusteringArgs

| Prop                 | Type                |
| -------------------- | ------------------- |
| **`id`**             | <code>string</code> |
| **`minClusterSize`** | <code>number</code> |


#### DestroyMapArgs

| Prop     | Type                |
| -------- | ------------------- |
| **`id`** | <code>string</code> |


#### CameraArgs

| Prop         | Type                                                  |
| ------------ | ----------------------------------------------------- |
| **`id`**     | <code>string</code>                                   |
| **`config`** | <code><a href="#cameraconfig">CameraConfig</a></code> |


#### CameraConfig

Configuration properties for a Google Map Camera

| Prop                    | Type                                      | Description                                                                                                            | Default            |
| ----------------------- | ----------------------------------------- | ---------------------------------------------------------------------------------------------------------------------- | ------------------ |
| **`coordinate`**        | <code><a href="#latlng">LatLng</a></code> | Location on the Earth towards which the camera points.                                                                 |                    |
| **`zoom`**              | <code>number</code>                       | Sets the zoom of the map.                                                                                              |                    |
| **`bearing`**           | <code>number</code>                       | Bearing of the camera, in degrees clockwise from true north.                                                           | <code>0</code>     |
| **`angle`**             | <code>number</code>                       | The angle, in degrees, of the camera from the nadir (directly facing the Earth). The only allowed values are 0 and 45. | <code>0</code>     |
| **`animate`**           | <code>boolean</code>                      | Animate the transition to the new Camera properties.                                                                   | <code>false</code> |
| **`animationDuration`** | <code>number</code>                       | This configuration option is not being used.                                                                           |                    |


#### MapTypeArgs

| Prop          | Type                                        |
| ------------- | ------------------------------------------- |
| **`id`**      | <code>string</code>                         |
| **`mapType`** | <code><a href="#maptype">MapType</a></code> |


#### IndoorMapArgs

| Prop          | Type                 |
| ------------- | -------------------- |
| **`id`**      | <code>string</code>  |
| **`enabled`** | <code>boolean</code> |


#### TrafficLayerArgs

| Prop          | Type                 |
| ------------- | -------------------- |
| **`id`**      | <code>string</code>  |
| **`enabled`** | <code>boolean</code> |


#### AccElementsArgs

| Prop          | Type                 |
| ------------- | -------------------- |
| **`id`**      | <code>string</code>  |
| **`enabled`** | <code>boolean</code> |


#### CurrentLocArgs

| Prop          | Type                 |
| ------------- | -------------------- |
| **`id`**      | <code>string</code>  |
| **`enabled`** | <code>boolean</code> |


#### PaddingArgs

| Prop          | Type                                              |
| ------------- | ------------------------------------------------- |
| **`id`**      | <code>string</code>                               |
| **`padding`** | <code><a href="#mappadding">MapPadding</a></code> |


#### MapPadding

Controls for setting padding on the 'visible' region of the view.

| Prop         | Type                |
| ------------ | ------------------- |
| **`top`**    | <code>number</code> |
| **`left`**   | <code>number</code> |
| **`right`**  | <code>number</code> |
| **`bottom`** | <code>number</code> |


#### MapBoundsArgs

| Prop            | Type                                                                  |
| --------------- | --------------------------------------------------------------------- |
| **`id`**        | <code>string</code>                                                   |
| **`mapBounds`** | <code>{ x: number; y: number; width: number; height: number; }</code> |


#### FitBoundsArgs

| Prop          | Type                      |
| ------------- | ------------------------- |
| **`id`**      | <code>string</code>       |
| **`bounds`**  | <code>LatLngBounds</code> |
| **`padding`** | <code>number</code>       |


#### MapBoundsContainsArgs

| Prop         | Type                                      |
| ------------ | ----------------------------------------- |
| **`bounds`** | <code>LatLngBounds</code>                 |
| **`point`**  | <code><a href="#latlng">LatLng</a></code> |


#### MapLayoutArgs

Layout rectangle for {@link NativeMapPlugin.updateLayout}, in CSS pixels relative to the WebView.

| Prop         | Type                | Description                                                |
| ------------ | ------------------- | ---------------------------------------------------------- |
| **`id`**     | <code>string</code> | Map instance id returned from {@link NativeMap.create}.    |
| **`x`**      | <code>number</code> | Distance from the left edge of the WebView, in CSS pixels. |
| **`y`**      | <code>number</code> | Distance from the top edge of the WebView, in CSS pixels.  |
| **`width`**  | <code>number</code> | Map width in CSS pixels.                                   |
| **`height`** | <code>number</code> | Map height in CSS pixels.                                  |


### Type Aliases


#### Position

A <a href="#position">Position</a> is an array of coordinates.
https://tools.ietf.org/html/rfc7946#section-3.1.1
Array should contain between two and three elements.
The previous GeoJSON specification allowed more elements (e.g., which could be used to represent M values),
but the current specification only allows X, Y, and (optionally) Z to be defined.

Note: the type will not be narrowed down to `[number, number] | [number, number, number]` due to
marginal benefits and the large impact of breaking change.

See previous discussions on the type narrowing:
- {@link https://github.com/DefinitelyTyped/DefinitelyTyped/pull/21590|Nov 2017}
- {@link https://github.com/DefinitelyTyped/DefinitelyTyped/discussions/67773|Dec 2023}
- {@link https://github.com/DefinitelyTyped/DefinitelyTyped/discussions/71441| Dec 2024}

One can use a
{@link https://www.typescriptlang.org/docs/handbook/2/narrowing.html#using-type-predicates|user-defined type guard that returns a type predicate}
to determine if a position is a 2D or 3D position.

<code>number[]</code>


#### Marker

Supports markers of either "legacy" or "advanced" types.

<code>google.maps.<a href="#marker">Marker</a> | google.maps.marker.AdvancedMarkerElement</code>


#### MapBoundsExtendArgs

<code><a href="#mapboundscontainsargs">MapBoundsContainsArgs</a></code>


### Enums


#### MapType

| Members         | Value                    | Description                              |
| --------------- | ------------------------ | ---------------------------------------- |
| **`Normal`**    | <code>'Normal'</code>    | Basic map.                               |
| **`Hybrid`**    | <code>'Hybrid'</code>    | Satellite imagery with roads and labels. |
| **`Satellite`** | <code>'Satellite'</code> | Satellite imagery with no labels.        |
| **`Terrain`**   | <code>'Terrain'</code>   | Topographic data.                        |
| **`None`**      | <code>'None'</code>      | No base map tiles.                       |

</docgen-api>
