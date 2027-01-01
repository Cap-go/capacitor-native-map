import { afterAll, afterEach, beforeAll, describe, expect, test } from 'bun:test';

import { collectWebCaptureRects } from './touch-routing';

function stubRect(el: HTMLElement, rect: { x: number; y: number; width: number; height: number }): void {
  el.getBoundingClientRect = () =>
    ({
      ...rect,
      left: rect.x,
      top: rect.y,
      right: rect.x + rect.width,
      bottom: rect.y + rect.height,
      toJSON: () => rect,
    }) as DOMRect;
}

// happy-dom does not inherit `pointer-events` in computed styles; browsers do (CSS spec).
// Resolve it like a browser: an element's own declaration wins, otherwise inherit from the parent.
const realGetComputedStyle = window.getComputedStyle.bind(window);
function resolvePointerEvents(el: Element | null): string {
  for (let current = el; current; current = current.parentElement) {
    const own = (current as HTMLElement).style?.pointerEvents;
    if (own && own !== 'inherit') {
      return own;
    }
  }
  return 'auto';
}

describe('collectWebCaptureRects', () => {
  beforeAll(() => {
    window.getComputedStyle = ((el: Element, pseudo?: string | null) => {
      const style = realGetComputedStyle(el, pseudo);
      return new Proxy(style, {
        get(target, prop) {
          if (prop === 'pointerEvents') {
            return resolvePointerEvents(el);
          }
          const value = Reflect.get(target, prop, target);
          return typeof value === 'function' ? value.bind(target) : value;
        },
      });
    }) as typeof window.getComputedStyle;
  });

  afterAll(() => {
    window.getComputedStyle = realGetComputedStyle;
  });

  afterEach(() => {
    document.body.innerHTML = '';
  });

  test('captures a re-enabled button inside a pointer-events:none overlay', () => {
    document.body.innerHTML = `
      <div id="wrapper" style="position: fixed; inset: 0; pointer-events: none">
        <div id="bar" data-map-overlay style="pointer-events: auto">
          <button id="btn" style="pointer-events: auto">Tap</button>
        </div>
      </div>`;
    const wrapper = document.getElementById('wrapper') as HTMLElement;
    const bar = document.getElementById('bar') as HTMLElement;
    const btn = document.getElementById('btn') as HTMLElement;
    stubRect(wrapper, { x: 0, y: 0, width: 390, height: 844 });
    stubRect(bar, { x: 16, y: 40, width: 358, height: 120 });
    stubRect(btn, { x: 250, y: 200, width: 120, height: 44 });

    const rects = collectWebCaptureRects();

    expect(rects).toContainEqual({ x: 250, y: 200, width: 120, height: 44 });
    expect(rects).toContainEqual({ x: 16, y: 40, width: 358, height: 120 });
    // The transparent pass-through wrapper must stay open to the map.
    expect(rects).not.toContainEqual({ x: 0, y: 0, width: 390, height: 844 });
  });

  test('skips elements that inherit pointer-events:none', () => {
    document.body.innerHTML = `
      <div style="pointer-events: none">
        <button id="btn">Tap</button>
      </div>`;
    stubRect(document.getElementById('btn') as HTMLElement, { x: 10, y: 10, width: 80, height: 30 });

    expect(collectWebCaptureRects()).toEqual([]);
  });

  test('skips elements hidden by an ancestor', () => {
    document.body.innerHTML = `
      <div style="visibility: hidden">
        <button id="btn" style="pointer-events: auto">Tap</button>
      </div>`;
    stubRect(document.getElementById('btn') as HTMLElement, { x: 10, y: 10, width: 80, height: 30 });

    expect(collectWebCaptureRects()).toEqual([]);
  });
});
