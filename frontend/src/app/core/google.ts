import { Capacitor } from '@capacitor/core';

interface TokenClient { requestAccessToken(): void; }
interface TokenOptions {
  client_id: string;
  scope: string;
  prompt: string;
  callback: (r: { access_token?: string }) => void;
  error_callback: (e: { type: string }) => void;
}
type GoogleWindow = { google?: { accounts: { oauth2: { initTokenClient(options: TokenOptions): TokenClient } } } };

/**
 * Prepara «Continuar con Google» y devuelve la función que abre la ventana para elegir cuenta. Hay que llamarla
 * directamente desde el clic o el navegador bloquea la ventana. Devuelve null en Android, donde Google no lo permite:
 * allí haría falta su inicio de sesión nativo.
 */
export async function prepareGoogle(clientId: string, onToken: (accessToken: string) => void, onError: (message: string) => void): Promise<(() => void) | null> {
  if (Capacitor.isNativePlatform()) return null;
  const w = window as unknown as GoogleWindow;
  if (!w.google) {
    await new Promise<void>((resolve, reject) => {
      const script = document.createElement('script');
      script.src = 'https://accounts.google.com/gsi/client';
      script.onload = () => resolve();
      script.onerror = () => reject(new Error('No se ha podido cargar el acceso con Google'));
      document.head.append(script);
    });
  }
  const client = w.google!.accounts.oauth2.initTokenClient({
    client_id: clientId,
    scope: 'openid email profile',
    prompt: 'select_account',
    callback: (r) => { if (r.access_token) onToken(r.access_token); },
    error_callback: (e) => { if (e.type === 'popup_failed_to_open') onError('El navegador ha bloqueado la ventana de Google'); },
  });
  return () => client.requestAccessToken();
}
