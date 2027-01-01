import type { CapacitorConfig } from '@capacitor/cli';

const config: CapacitorConfig = {
  appId: 'app.capgo.nativemap',
  appName: 'Capgo Native Map',
  webDir: 'dist',
  bundledWebRuntime: false,
  server: {
    androidScheme: 'https',
  },
  plugins: {
    NativeMap: {
      nativeSurface: true,
    },
  },
};

export default config;
