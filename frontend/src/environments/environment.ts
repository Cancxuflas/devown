/**
 * Dirección de la API. En Android, `localhost` es el propio dispositivo: `adb reverse tcp:8080 tcp:8080`
 * lo conecta con el ordenador, tanto en el emulador como en un móvil por USB. Desde Android 17 una app no
 * puede usar 10.0.2.2 ni otras direcciones de la red local sin un permiso adicional.
 */
export const environment = {
  apiUrl: 'http://localhost:8080',
};
