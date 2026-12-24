import type { CapacitorConfig } from '@capacitor/cli';

const config: CapacitorConfig = {
  appId: 'com.devown.app',
  appName: 'Devown',
  webDir: 'www',
  // Solo para desarrollo: la API local no tiene HTTPS. En producción, quitar "server" y usar una API con HTTPS.
  server: { androidScheme: 'http', cleartext: true },
  // Iconos claros en la barra de estado: la cabecera siempre es oscura.
  plugins: { SystemBars: { style: 'DARK' } },
};

export default config;
