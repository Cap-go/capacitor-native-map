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

  test('explicit empty markers override low-level markers while omitted markers preserve them', async () => {
    const options = { markers: JSON.stringify([{ id: 'existing', lat: 1, lng: 2 }]) };
    const canvas = document.createElement('canvas');
    const inherited = new NativeMapSurface(canvas, { options });
    await inherited.start();
    expect(capturedClientCalls[0].options.options).toEqual({ markers: options.markers });
    await inherited.stop();

    const cleared = new NativeMapSurface(canvas, { options, markers: [] });
    await cleared.start();
    expect(capturedClientCalls[1].options.options).toEqual({ markers: '[]' });
    await cleared.stop();
  });

  test('restores caller canvas touch handling after startup failure and stop', async () => {
    const canvas = document.createElement('canvas');
    const surface = new NativeMapSurface(canvas);
    clientStart.mockRejectedValueOnce(new Error('start failed'));
    await expect(surface.start()).rejects.toThrow('start failed');
    expect(canvas.style.getPropertyValue('touch-action')).toBe('');

    canvas.style.setProperty('touch-action', 'pan-y', 'important');
    await surface.start();
    await surface.start();
    expect(canvas.style.getPropertyValue('touch-action')).toBe('none');
    await surface.stop();
    expect(canvas.style.getPropertyValue('touch-action')).toBe('pan-y');
    expect(canvas.style.getPropertyPriority('touch-action')).toBe('important');
  });

  test('leaves page gestures enabled on caller and managed canvases when forwardInput is false', async () => {
    const canvas = document.createElement('canvas');
    canvas.style.setProperty('touch-action', 'pan-y', 'important');
    const caller = new NativeMapSurface(canvas, { forwardInput: false });
    await caller.start();
    expect(canvas.style.getPropertyValue('touch-action')).toBe('pan-y');
    expect(canvas.style.getPropertyPriority('touch-action')).toBe('important');
    await caller.stop();
    expect(canvas.style.getPropertyValue('touch-action')).toBe('pan-y');

    const container = document.createElement('div');
    const managed = new NativeMapSurface(container, { forwardInput: false });
    await managed.start();
    expect(capturedClientCalls[1].options.forwardInput).toBe(false);
    expect(capturedClientCalls[1].canvas.style.getPropertyValue('touch-action')).toBe('');
    await managed.stop();
    expect(container.childElementCount).toBe(0);
  });

  test('rejects non-finite camera fields before sending a command', async () => {
    const surface = new NativeMapSurface(document.createElement('canvas'));
    await surface.start();
    for (const field of ['lat', 'lng', 'zoom']) {
      for (const value of [NaN, Infinity, -Infinity]) {
        await expect(surface.setCamera({ lat: 0, lng: 0, [field]: value })).rejects.toThrow(TypeError);
      }
    }
    expect(clientSendCommand).not.toHaveBeenCalled();
    await surface.setCamera({ lat: 0, lng: 0 });
    expect(clientSendCommand).toHaveBeenCalledWith('setCamera', { lat: '0', lng: '0' });
    await surface.stop();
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

  test('retries failed starts in both modes and cleans up managed canvases', async () => {
    const host = document.createElement('div');
    const stream = new NativeMapSurface(host);
    clientStart.mockRejectedValueOnce(new Error('start failed'));
    await expect(stream.start()).rejects.toThrow('start failed');
    expect(host.childElementCount).toBe(0);
    expect(clientStop).toHaveBeenCalledTimes(1);
    await stream.start();
    expect(clientStart).toHaveBeenCalledTimes(2);
    await stream.stop();

    const view = new NativeMapSurface(host, { mode: 'same-layer' });
    viewMount.mockRejectedValueOnce(new Error('mount failed'));
    await expect(view.start()).rejects.toThrow('mount failed');
    expect(viewUnmount).toHaveBeenCalledTimes(1);
    await view.start();
    expect(viewMount).toHaveBeenCalledTimes(2);
    await view.stop();
  });

  test('waits for startup and keeps a caller-owned canvas reusable', async () => {
    let finish!: () => void;
    clientStart.mockImplementationOnce(() => new Promise<void>((resolve) => (finish = resolve)));
    const canvas = document.createElement('canvas');
    const stream = new NativeMapSurface(canvas, { useWorker: true });
    const starting = stream.start();
    const stopping = stream.stop();
    await Promise.resolve();
    expect(clientStop).not.toHaveBeenCalled();
    finish();
    await Promise.all([starting, stopping]);
    expect(clientStop).toHaveBeenCalledTimes(1);
    await stream.start();
    expect(capturedClientCalls.map((call) => call.options.useWorker)).toEqual([false, false]);
    await stream.stop();
  });

  test('coalesces attribute changes, replaces transferred canvases and cancels detached restarts', async () => {
    defineNativeMapCanvasElement();
    const element = document.createElement('native-map-canvas') as InstanceType<typeof NativeMapCanvasElement>;
    document.body.appendChild(element);
    await element.restart();
    element.setAttribute('lat', '12');
    element.setAttribute('lng', '34');
    await new Promise((resolve) => setTimeout(resolve, 0));
    expect(clientStart).toHaveBeenCalledTimes(2);
    expect(capturedClientCalls[1].canvas).not.toBe(capturedClientCalls[0].canvas);
    expect(capturedClientCalls[1].options.options).toEqual({ lat: '12', lng: '34' });
    const pending = element.restart();
    element.remove();
    await pending;
    await new Promise((resolve) => setTimeout(resolve, 0));
    expect(clientStart).toHaveBeenCalledTimes(2);
    expect(clientStop).toHaveBeenCalledTimes(2);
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
