/* eslint-disable @typescript-eslint/no-namespace */
import type { NativeMapPluginConfig } from './definitions';
import { LatLngBounds, MapType, Marker, Polygon, Circle, Polyline, StyleSpan } from './definitions';
import { NativeMap } from './map';
import {
  NativeMapSurface,
  NativeMapCanvasElement,
  defineNativeMapCanvasElement,
  type NativeMapSurfaceMode,
  type NativeMapSurfaceMarker,
  type NativeMapSurfaceCamera,
  type GenerateNearbyPinsOptions,
  type NativeMapSurfaceOptions,
} from './native-surface';

export {
  NativeMap,
  LatLngBounds,
  MapType,
  Marker,
  Polygon,
  Circle,
  Polyline,
  StyleSpan,
  NativeMapSurface,
  NativeMapCanvasElement,
  defineNativeMapCanvasElement,
};

export type {
  NativeMapSurfaceMode,
  NativeMapSurfaceMarker,
  NativeMapSurfaceCamera,
  GenerateNearbyPinsOptions,
  NativeMapSurfaceOptions,
  NativeMapPluginConfig,
};

declare global {
  export namespace JSX {
    export interface IntrinsicElements {
      'capacitor-native-map': any;
      'native-map-canvas': any;
    }
  }
}
