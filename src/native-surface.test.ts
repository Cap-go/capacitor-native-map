import { afterEach, beforeEach, describe, expect, mock, test } from 'bun:test';

const clientStart = mock(async (): Promise<void> => undefined);
const clientStop = mock(async (): Promise<void> => undefined);
const clientSendCommand = mock(async (command: string, payload?: Record<string, string>) => ({
  result: { ok: true, command, payload },
}));
const clientRequestKeyFrame = mock((): void => undefined);

const viewMount = mock(async () => 'same-layer' as const);
const viewUnmount = mock(async (): Promise<void> => undefined);
const viewSetVisible = mock(async (): Promise<void> => undefined);
const viewSyncGeometry = mock(async (): Promise<void> => undefined);

const capturedClientCalls: { canvas: HTMLCanvasElement; options: Record<string, unknown> }[] = [];
const capturedViewCalls: { element: HTMLElement; options: Record<string, unknown> }[] = [];

mock.module('@capgo/capacitor-native-surface', () => ({
  NativeSurfaceClient: class MockNativeSurfaceClient {
    public readonly surfaceId: string;
    constructor(canvas: HTMLCanvasElement, options: Record<string, unknown>) {
      this.surfaceId = String(options.surfaceId ?? 'mock');
      capturedClientCalls.push({ canvas, options });
    }
    start = clientStart;
    stop = clientStop;
    sendCommand = clientSendCommand;
    requestKeyFrame = clientRequestKeyFrame;
  },
  NativeViewController: class MockNativeViewController {
    public readonly surfaceId: string;
    constructor(element: HTMLElement, options: Record<string, unknown>) {
      this.surfaceId = String(options.surfaceId ?? 'mock');
      capturedViewCalls.push({ element, options });
    }
    mount = viewMount;
    unmount = viewUnmount;
    setVisible = viewSetVisible;
    syncGeometry = viewSyncGeometry;
  },
}));

const { NativeMapSurface, NativeMapCanvasElement, defineNativeMapCanvasElement } = await import('./native-surface');

describe('NativeMapSurface', () => {
  beforeEach(() => {
    capturedClientCalls.length = 0;
    capturedViewCalls.length = 0;
    clientStart.mockClear();
    clientStop.mockClear();
    clientSendCommand.mockClear();
    clientRequestKeyFrame.mockClear();
    viewMount.mockClear();
    viewUnmount.mockClear();
    viewSetVisible.mockClear();
    viewSyncGeometry.mockClear();
  });

  afterEach(() => {
    document.body.innerHTML = '';
  });

  test('starts Mode A canvas stream with native-map producer and forwards commands', async () => {
    const canvas = document.createElement('canvas');
    document.body.appendChild(canvas);

    const surface = new NativeMapSurface(canvas, {
      mode: 'canvas',
      surfaceId: 'map-a',
      lat: 48.8566,
      lng: 2.3522,
      zoom: 13,
      mapType: 'hybrid',
      markers: [{ id: 'm1', lat: 48.8566, lng: 2.3522, title: 'Paris' }],
    });

    await surface.start();

    expect(clientStart).toHaveBeenCalledTimes(1);
    expect(capturedClientCalls).toHaveLength(1);
    expect(capturedClientCalls[0].canvas).toBe(canvas);
    expect(capturedClientCalls[0].options.producer).toBe('native-map');
    expect(capturedClientCalls[0].options.surfaceId).toBe('map-a');
    expect(capturedClientCalls[0].options.options).toEqual({
      lat: '48.8566',
      lng: '2.3522',
      zoom: '13',
      mapType: 'hybrid',
      markers: JSON.stringify([{ id: 'm1', lat: 48.8566, lng: 2.3522, title: 'Paris' }]),
    });

    await surface.setCamera({ lat: 37.7749, lng: -122.4194, zoom: 11 });
    expect(clientSendCommand).toHaveBeenCalledWith('setCamera', {
      lat: '37.7749',
      lng: '-122.4194',
      zoom: '11',
    });

    await surface.setMarkers([{ id: 'sf', lat: 37.7749, lng: -122.4194, title: 'SF' }]);
    expect(clientSendCommand).toHaveBeenCalledWith('setMarkers', {
      markers: JSON.stringify([{ id: 'sf', lat: 37.7749, lng: -122.4194, title: 'SF' }]),
    });

    await surface.setMapType('satellite');
    expect(clientSendCommand).toHaveBeenCalledWith('setMapType', { mapType: 'satellite' });

    await surface.generateNearbyPins({ count: 250, radiusMeters: 1500 });
    expect(clientSendCommand).toHaveBeenCalledWith('generateNearbyPins', {
      count: '250',
      radiusMeters: '1500',
    });

    surface.requestKeyFrame();
    expect(clientRequestKeyFrame).toHaveBeenCalledTimes(1);

    await surface.stop();
    expect(clientStop).toHaveBeenCalledTimes(1);
  });

  test('starts Mode B same-layer view with native-map-view provider', async () => {
    const container = document.createElement('div');
    document.body.appendChild(container);

    const surface = new NativeMapSurface(container, {
      mode: 'same-layer',
      surfaceId: 'map-b',
      lat: 32.65,
      lng: -16.91,
      zoom: 12,
      nearbyPins: 50,
    });

    await surface.start();

    expect(viewMount).toHaveBeenCalledTimes(1);
    expect(surface.resolvedPlacement).toBe('same-layer');
    expect(capturedViewCalls).toHaveLength(1);
    expect(capturedViewCalls[0].element).toBe(container);
    expect(capturedViewCalls[0].options.viewType).toBe('native-map-view');
    expect(capturedViewCalls[0].options.placement).toBe('same-layer');
    expect(capturedViewCalls[0].options.options).toEqual({
      lat: '32.65',
      lng: '-16.91',
      zoom: '12',
      nearbyPins: '50',
    });

    await surface.setVisible(false);
    expect(viewSetVisible).toHaveBeenCalledWith(false);

    await surface.syncGeometry();
    expect(viewSyncGeometry).toHaveBeenCalledTimes(1);

    await surface.stop();
    expect(viewUnmount).toHaveBeenCalledTimes(1);
  });

  test('defines and mounts <native-map-canvas> custom element', async () => {
    defineNativeMapCanvasElement();
    expect(customElements.get('native-map-canvas')).toBe(NativeMapCanvasElement);

    const el = document.createElement('native-map-canvas') as InstanceType<typeof NativeMapCanvasElement>;
    el.setAttribute('lat', '35.6762');
    el.setAttribute('lng', '139.6503');
    el.setAttribute('zoom', '14');
    el.setAttribute('nearby-pins', '100');
    document.body.appendChild(el);

    await new Promise((resolve) => setTimeout(resolve, 10));

    expect(clientStart).toHaveBeenCalledTimes(1);
    expect(capturedClientCalls[0].options.producer).toBe('native-map');
    expect(capturedClientCalls[0].options.options).toEqual({
      lat: '35.6762',
      lng: '139.6503',
      zoom: '14',
      nearbyPins: '100',
    });

    await el.setMapType('terrain');
    expect(clientSendCommand).toHaveBeenCalledWith('setMapType', { mapType: 'terrain' });

    el.remove();
    await new Promise((resolve) => setTimeout(resolve, 10));
    expect(clientStop).toHaveBeenCalledTimes(1);
  });
});
