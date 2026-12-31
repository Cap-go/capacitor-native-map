import { nodeResolve } from '@rollup/plugin-node-resolve';

export default {
  input: 'dist/esm/index.js',
  plugins: [nodeResolve({ preferBuiltins: false })],
  output: [
    {
      file: 'dist/plugin.js',
      format: 'iife',
      name: 'capacitorNativeMap',
      globals: {
        '@capacitor/core': 'capacitorExports',
        '@capgo/capacitor-native-surface': 'capacitorNativeSurface',
      },
      sourcemap: true,
      inlineDynamicImports: true,
    },
    {
      file: 'dist/plugin.cjs.js',
      format: 'cjs',
      sourcemap: true,
      inlineDynamicImports: true,
    },
  ],
  external: ['@capacitor/core', '@capgo/capacitor-native-surface'],
};
