import { defineConfig } from 'vite';
import react from '@vitejs/plugin-react';

// Everything is bundled locally into dist/ and copied into the APK by `cap sync`.
// base './' keeps asset URLs relative so the WebView never needs a network host.
export default defineConfig({
  base: './',
  plugins: [react()],
  build: { outDir: 'dist', emptyOutDir: true, target: 'es2022' },
});
