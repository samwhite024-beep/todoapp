import type { CapacitorConfig } from '@capacitor/cli';

const config: CapacitorConfig = {
  appId: 'com.familytodo.spike',
  appName: 'FamilyToDo SPIKE (test only)',
  webDir: 'dist',
  // No server.url: the app loads only the bundled assets. No dev server, no network host.
  android: { allowMixedContent: false },
};

export default config;
