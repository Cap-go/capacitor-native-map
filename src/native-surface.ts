import {
  NativeSurfaceClient,
  NativeViewController,
  type NativeViewPlacement,
  type SendSurfaceCommandResult,
  type SurfaceTelemetry,
} from '@capgo/capacitor-native-surface';

import type { MapType } from './definitions';

/**
 * Rendering mode for {@link NativeMapSurface}.
 *
 * - `'canvas'` (Mode A): Streams live native map frames (Apple MapKit snapshots on iOS,
 *   hardware-accelerated map + optional Google Maps snapshot on Android) into a DOM `<canvas>`
 *   at 60 FPS with full CSS z-index, transforms, border-radius, and scroll participation.
 * - `'same-layer'` (Mode B): Mounts a full 3D vector `MKMapView` (iOS) / Google `MapView` (Android)
 *   via `@capgo/capacitor-native-surface`'s `NativeViewController`.
 */
export type NativeMapSurfaceMode = 'canvas' | 'same-layer';

/**
 * Pin definition accepted by {@link NativeMapSurface.setMarkers} and initial options.
 */
export interface NativeMapSurfaceMarker {
  /**
   * Optional unique identifier for the pin.
   */
  id?: string;
  /**
   * Latitude in degrees (`[-85.0511, 85.0511]`).
   */
  lat: number;
  /**
   * Longitude in degrees (`[-180, 180]`).
   */
  lng: number;
  /**
   * Optional display title shown when the pin is tapped.
   */
  title?: string;
  /**
   * Optional hex color (e.g. `'#14b8a6'`).
   */
  color?: string;
}

/**
 * Camera parameters for {@link NativeMapSurface.setCamera}.
 */
export interface NativeMapSurfaceCamera {
  /**
   * Target latitude in degrees.
   */
  lat: number;
  /**
   * Target longitude in degrees.
   */
  lng: number;
  /**
   * Optional zoom level (`1`..`20`). In iOS canvas mode, MapKit snapshots
   * are limited to half the world on each axis, so the minimum depends on canvas size.
   */
  zoom?: number;
  /**
   * Optional map type to apply alongside the camera move.
   */
  mapType?: MapType | string;
}

/**
 * Options for {@link NativeMapSurface.generateNearbyPins}.
 */
export interface GenerateNearbyPinsOptions {
  /**
   * Number of synthetic nearby pins to generate (`1`..`10000`).
   *
   * @default 500
   */
  count?: number;
  /**
   * Sampling radius in meters (`50`..`500000`).
   *
   * @default 3000
   */
  radiusMeters?: number;
  /**
   * Optional center latitude (defaults to the map's current center).
   */
  lat?: number;
  /**
   * Optional center longitude (defaults to the map's current center).
   */
  lng?: number;
}

/**
 * Configuration options for {@link NativeMapSurface}.
 */
export interface NativeMapSurfaceOptions {
  /**
   * Surface rendering mode (`'canvas'` for Mode A GPU-to-Canvas, `'same-layer'` for Mode B native view).
   *
   * @default 'canvas'
   */
  mode?: NativeMapSurfaceMode;
  /**
   * Optional stable surface identifier.
   */
  surfaceId?: string;
  /**
   * Initial center latitude in degrees.
   */
  lat?: number;
  /**
   * Initial center longitude in degrees.
   */
  lng?: number;
  /**
   * Initial zoom level (`1`..`20`). In iOS canvas mode, MapKit snapshots
   * are limited to half the world on each axis, so the minimum depends on canvas size.
   */
  zoom?: number;
  /**
   * Initial map type (`'standard'`, `'normal'`, `'satellite'`, `'hybrid'`, `'terrain'`, `'mutedStandard'`).
   */
  mapType?: MapType | string;
  /**
   * Optional initial markers.
   */
  markers?: NativeMapSurfaceMarker[];
  /**
   * Optional count of initial nearby pins to sample around the initial center.
   * Android same-layer maps cap generated pins at 500 to bound main-thread work.
   */
  nearbyPins?: number;
  /**
   * Radius in meters used when `nearbyPins` is specified.
   */
  radiusMeters?: number;
  /**
   * Target FPS for Mode A `'canvas'` streaming.
   *
   * @default 60
   */
  fps?: number;
  /**
   * Target H.264 bitrate in bits/sec for Mode A `'canvas'` streaming.
   *
   * @default 12000000
   */
  bitrate?: number;
  /**
   * Optional fixed pixel width for Mode A `'canvas'` streaming.
   */
  width?: number;
  /**
   * Optional fixed pixel height for Mode A `'canvas'` streaming.
   */
  height?: number;
  /**
   * Prefer OffscreenCanvas Web Worker decoding in Mode A `'canvas'` streaming.
   * Caller-owned canvases always decode on the main thread so they can be restarted.
   *
   * @default true
   */
  useWorker?: boolean;
  /**
   * Forward pointer and pinch gestures from the `<canvas>` to the native map producer.
   *
   * @default true
   */
  forwardInput?: boolean;
  /**
   * Automatically resize the Mode A stream when the canvas element resizes.
   *
   * @default true
   */
  autoResize?: boolean;
  /**
   * Placement strategy for Mode B `'same-layer'` hosting.
   *
   * @default 'same-layer'
   */
  placement?: NativeViewPlacement;
  /**
   * Optional enclosing overflow scroll container for Mode B `'same-layer'` embedding.
   */
  scrollContainer?: HTMLElement | null;
  /**
   * Additional producer/provider string options (for example `{ mapId: 'my-map' }`).
   */
  options?: Record<string, string>;
  /**
   * Called ~2x/sec with live Mode A streaming telemetry.
   */
  onTelemetry?: (stats: SurfaceTelemetry) => void;
  /**
   * Called on unrecoverable Mode A transport or decoder error.
   */
  onError?: (error: Error) => void;
}

function buildNativeOptions(options: NativeMapSurfaceOptions): Record<string, string> {
  const nativeOptions: Record<string, string> = { ...(options.options ?? {}) };
  if (typeof options.lat === 'number' && Number.isFinite(options.lat)) {
    nativeOptions.lat = String(options.lat);
  }
  if (typeof options.lng === 'number' && Number.isFinite(options.lng)) {
    nativeOptions.lng = String(options.lng);
  }
  if (typeof options.zoom === 'number' && Number.isFinite(options.zoom)) {
    nativeOptions.zoom = String(options.zoom);
  }
  if (options.mapType !== undefined) {
    nativeOptions.mapType = String(options.mapType);
  }
  if (options.markers !== undefined) {
    nativeOptions.markers = JSON.stringify(options.markers);
  }
  if (typeof options.nearbyPins === 'number' && Number.isFinite(options.nearbyPins) && options.nearbyPins > 0) {
    nativeOptions.nearbyPins = String(Math.round(options.nearbyPins));
  }
  if (typeof options.radiusMeters === 'number' && Number.isFinite(options.radiusMeters) && options.radiusMeters > 0) {
    nativeOptions.radiusMeters = String(options.radiusMeters);
  }
  return nativeOptions;
}

/**
 * High-level helper integrating `@capgo/capacitor-native-map` with `@capgo/capacitor-native-surface`.
 *
 * Supports:
 * - `mode: 'canvas'` (Mode A): streams live native map frames via `NativeSurfaceClient` (`producer: 'native-map'`).
 * - `mode: 'same-layer'` (Mode B): mounts a genuine `MKMapView` / Google `MapView` via `NativeViewController` (`viewType: 'native-map-view'`).
 */
export class NativeMapSurface {
  public readonly mode: NativeMapSurfaceMode;
  public readonly surfaceId: string;
  public resolvedPlacement?: NativeViewPlacement;

  private readonly element: HTMLElement;
  private readonly options: NativeMapSurfaceOptions;
  private client: NativeSurfaceClient | null = null;
  private viewController: NativeViewController | null = null;
  private lifecycle = Promise.resolve();
  private previousTouchAction?: { value: string; priority: string };
  private managedCanvas: HTMLCanvasElement | null = null;

  constructor(element: HTMLCanvasElement | HTMLElement, options: NativeMapSurfaceOptions = {}) {
    this.element = element;
    this.options = options;
    this.mode = options.mode ?? 'canvas';
    this.surfaceId = options.surfaceId ?? `nmap_${Math.random().toString(36).slice(2, 10)}`;
  }

  /**
   * Starts the Mode A GPU-to-Canvas stream or mounts the Mode B native map view.
   */
  public start(): Promise<void> {
    return this.enqueue(async () => {
      try {
        await this.open();
      } catch (error) {
        await this.close().catch(() => undefined);
        throw error;
      }
    });
  }

  private enqueue(operation: () => Promise<void>): Promise<void> {
    const result = this.lifecycle.then(operation);
    this.lifecycle = result.catch(() => undefined);
    return result;
  }

  private async open(): Promise<void> {
    const nativeOptions = buildNativeOptions(this.options);

    if (this.mode === 'same-layer') {
      if (this.viewController) return;
      this.viewController = new NativeViewController(this.element, {
        surfaceId: this.surfaceId,
        viewType: 'native-map-view',
        placement: this.options.placement ?? 'same-layer',
        scrollContainer: this.options.scrollContainer,
        options: nativeOptions,
      });
      this.resolvedPlacement = await this.viewController.mount();
      return;
    }

    if (this.client) return;
    const canvas = this.resolveCanvasElement();
    this.client = new NativeSurfaceClient(canvas, {
      surfaceId: this.surfaceId,
      producer: 'native-map',
      width: this.options.width,
      height: this.options.height,
      fps: this.options.fps ?? 60,
      bitrate: this.options.bitrate ?? 12_000_000,
      useWorker: this.managedCanvas ? this.options.useWorker : false,
      forwardInput: this.options.forwardInput,
      autoResize: this.options.autoResize,
      options: nativeOptions,
      onTelemetry: this.options.onTelemetry,
      onError: this.options.onError,
    });
    await this.client.start();
  }

  /**
   * Stops the active Mode A stream or unmounts the Mode B native map view.
   */
  public stop(): Promise<void> {
    return this.enqueue(() => this.close());
  }

  private async close(): Promise<void> {
    try {
      await this.client?.stop();
      await this.viewController?.unmount();
    } finally {
      this.client = null;
      this.viewController = null;
      this.resolvedPlacement = undefined;
      if (this.previousTouchAction) {
        const { value, priority } = this.previousTouchAction;
        this.element.style.setProperty('touch-action', value, priority);
        this.previousTouchAction = undefined;
      }
      this.managedCanvas?.remove();
      this.managedCanvas = null;
    }
  }

  /**
   * Moves the native map camera (Mode A `'canvas'` mode).
   */
  public async setCamera(camera: NativeMapSurfaceCamera): Promise<SendSurfaceCommandResult> {
    if (
      !Number.isFinite(camera.lat) ||
      !Number.isFinite(camera.lng) ||
      (camera.zoom !== undefined && !Number.isFinite(camera.zoom))
    ) {
      throw new TypeError('Camera latitude, longitude and zoom must be finite numbers.');
    }
    const payload: Record<string, string> = {
      lat: String(camera.lat),
      lng: String(camera.lng),
    };
    if (camera.zoom !== undefined) {
      payload.zoom = String(camera.zoom);
    }
    if (camera.mapType !== undefined) {
      payload.mapType = String(camera.mapType);
    }
    return this.sendCommand('setCamera', payload);
  }

  /**
   * Replaces the displayed marker set (Mode A `'canvas'` mode).
   */
  public async setMarkers(markers: NativeMapSurfaceMarker[]): Promise<SendSurfaceCommandResult> {
    return this.sendCommand('setMarkers', {
      markers: JSON.stringify(markers),
    });
  }

  /**
   * Switches the base map imagery style (Mode A `'canvas'` mode).
   */
  public async setMapType(mapType: MapType | string): Promise<SendSurfaceCommandResult> {
    return this.sendCommand('setMapType', {
      mapType: String(mapType),
    });
  }

  /**
   * Generates synthetic equal-area pins around the current or supplied center (Mode A `'canvas'` mode).
   */
  public async generateNearbyPins(options: GenerateNearbyPinsOptions = {}): Promise<SendSurfaceCommandResult> {
    const payload: Record<string, string> = {};
    if (options.count !== undefined) {
      payload.count = String(Math.round(options.count));
    }
    if (options.radiusMeters !== undefined) {
      payload.radiusMeters = String(options.radiusMeters);
    }
    if (options.lat !== undefined) {
      payload.lat = String(options.lat);
    }
    if (options.lng !== undefined) {
      payload.lng = String(options.lng);
    }
    return this.sendCommand('generateNearbyPins', payload);
  }

  /**
   * Sends an arbitrary structured command to the active Mode A `'native-map'` producer.
   */
  public async sendCommand(command: string, payload?: Record<string, string>): Promise<SendSurfaceCommandResult> {
    if (!this.client) {
      return { result: {} };
    }
    return this.client.sendCommand(command, payload);
  }

  /**
   * Requests a fresh H.264 keyframe in Mode A `'canvas'` mode.
   */
  public requestKeyFrame(): void {
    this.client?.requestKeyFrame();
  }

  /**
   * Shows or hides a Mode B `'same-layer'` native map view without destroying its state.
   */
  public async setVisible(visible: boolean): Promise<void> {
    await this.viewController?.setVisible(visible);
  }

  /**
   * Synchronizes Mode B `'same-layer'` native map geometry with its DOM element.
   */
  public async syncGeometry(): Promise<void> {
    await this.viewController?.syncGeometry();
  }

  private resolveCanvasElement(): HTMLCanvasElement {
    if (this.element.tagName.toLowerCase() === 'canvas') {
      if (this.options.forwardInput === false) return this.element as HTMLCanvasElement;
      const { style } = this.element;
      this.previousTouchAction = {
        value: style.getPropertyValue('touch-action'),
        priority: style.getPropertyPriority('touch-action'),
      };
      style.setProperty('touch-action', 'none');
      return this.element as HTMLCanvasElement;
    }
    const canvas = document.createElement('canvas');
    canvas.style.display = 'block';
    canvas.style.width = '100%';
    canvas.style.height = '100%';
    if (this.options.forwardInput !== false) canvas.style.touchAction = 'none';
    this.element.appendChild(canvas);
    this.managedCanvas = canvas;
    return canvas;
  }
}

/**
 * Zero-framework Custom Element: `<native-map-canvas lat="37.7749" lng="-122.4194" zoom="12"></native-map-canvas>`
 * Renders native maps directly into a DOM `<canvas>` via `@capgo/capacitor-native-surface` Mode A.
 */
export class NativeMapCanvasElement extends HTMLElement {
  private readonly container: HTMLDivElement;
  private generation = 0;
  private changes = Promise.resolve();
  private surface: NativeMapSurface | null = null;

  static get observedAttributes(): string[] {
    return [
      'lat',
      'lng',
      'zoom',
      'map-type',
      'fps',
      'bitrate',
      'surface-id',
      'nearby-pins',
      'radius-meters',
      'markers',
      'options',
    ];
  }

  constructor() {
    super();
    const shadow = this.attachShadow({ mode: 'open' });
    const style = document.createElement('style');
    style.textContent = `
      :host {
        display: block;
        position: relative;
        overflow: hidden;
      }
      div {
        display: block;
        width: 100%;
        height: 100%;
      }
    `;
    this.container = document.createElement('div');
    shadow.append(style, this.container);
  }

  connectedCallback(): void {
    void this.restart();
  }

  disconnectedCallback(): void {
    void this.restart();
  }

  attributeChangedCallback(): void {
    if (this.isConnected) {
      void this.restart();
    }
  }

  public restart(): Promise<void> {
    const generation = ++this.generation;
    const result = this.changes.then(() => this.replaceSurface(generation));
    this.changes = result.catch((error) => {
      this.dispatchEvent(new CustomEvent('surface-error', { detail: error }));
    });
    return result;
  }

  private async replaceSurface(generation: number): Promise<void> {
    if (generation !== this.generation) return;
    if (this.surface) {
      await this.surface.stop();
      this.surface = null;
    }

    if (generation !== this.generation || !this.isConnected) return;

    const lat = this.parseNumberAttr('lat');
    const lng = this.parseNumberAttr('lng');
    const zoom = this.parseNumberAttr('zoom');
    const fps = this.parseNumberAttr('fps') ?? 60;
    const bitrate = this.parseNumberAttr('bitrate') ?? 12_000_000;
    const nearbyPins = this.parseNumberAttr('nearby-pins');
    const radiusMeters = this.parseNumberAttr('radius-meters');
    const mapType = this.getAttribute('map-type') || undefined;
    const surfaceId = this.getAttribute('surface-id') || undefined;

    let markers: NativeMapSurfaceMarker[] | undefined;
    const rawMarkers = this.getAttribute('markers');
    if (rawMarkers) {
      try {
        const parsed = JSON.parse(rawMarkers);
        if (Array.isArray(parsed)) {
          markers = parsed as NativeMapSurfaceMarker[];
        }
      } catch {
        markers = undefined;
      }
    }

    let extraOptions: Record<string, string> | undefined;
    const rawOptions = this.getAttribute('options');
    if (rawOptions) {
      try {
        const obj = JSON.parse(rawOptions) as Record<string, unknown>;
        extraOptions = {};
        for (const [key, value] of Object.entries(obj)) {
          extraOptions[key] = String(value);
        }
      } catch {
        extraOptions = undefined;
      }
    }

    const surface = new NativeMapSurface(this.container, {
      mode: 'canvas',
      surfaceId,
      lat,
      lng,
      zoom,
      mapType,
      markers,
      nearbyPins,
      radiusMeters,
      fps,
      bitrate,
      options: extraOptions,
      onTelemetry: (stats: SurfaceTelemetry) => {
        this.dispatchEvent(new CustomEvent('telemetry', { detail: stats }));
      },
      onError: (error: Error) => {
        this.dispatchEvent(new CustomEvent('surface-error', { detail: error }));
      },
    });

    await surface.start();
    if (generation !== this.generation || !this.isConnected) {
      await surface.stop();
      return;
    }
    this.surface = surface;
  }

  public async setCamera(camera: NativeMapSurfaceCamera): Promise<SendSurfaceCommandResult> {
    if (!this.surface) return { result: {} };
    return this.surface.setCamera(camera);
  }

  public async setMarkers(markers: NativeMapSurfaceMarker[]): Promise<SendSurfaceCommandResult> {
    if (!this.surface) return { result: {} };
    return this.surface.setMarkers(markers);
  }

  public async setMapType(mapType: MapType | string): Promise<SendSurfaceCommandResult> {
    if (!this.surface) return { result: {} };
    return this.surface.setMapType(mapType);
  }

  public async generateNearbyPins(options?: GenerateNearbyPinsOptions): Promise<SendSurfaceCommandResult> {
    if (!this.surface) return { result: {} };
    return this.surface.generateNearbyPins(options);
  }

  public async sendCommand(command: string, payload?: Record<string, string>): Promise<SendSurfaceCommandResult> {
    if (!this.surface) return { result: {} };
    return this.surface.sendCommand(command, payload);
  }

  private parseNumberAttr(name: string): number | undefined {
    const raw = this.getAttribute(name);
    if (raw === null || raw.trim() === '') return undefined;
    const value = Number(raw);
    return Number.isFinite(value) ? value : undefined;
  }
}

/**
 * Registers the `<native-map-canvas>` custom element if not already defined.
 */
export function defineNativeMapCanvasElement(tagName = 'native-map-canvas'): void {
  if (typeof customElements !== 'undefined' && !customElements.get(tagName)) {
    customElements.define(tagName, NativeMapCanvasElement);
  }
}
