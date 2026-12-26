/** En Vercel la web y la API comparten dominio (ver vercel.json), también en las versiones de prueba. */
export const environment = {
  apiUrl: window.location.origin,
};
