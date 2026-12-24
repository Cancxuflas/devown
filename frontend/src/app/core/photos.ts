import { Injectable, inject } from '@angular/core';
import { Api } from './api';

const SIDE = 512;

/** Fotos de perfil. Son privadas: se piden con el token y se guardan en memoria para no repetir la descarga. */
@Injectable({ providedIn: 'root' })
export class Photos {
  private readonly api = inject(Api);
  private readonly urls = new Map<string, Promise<string | null>>();

  /** El identificador de la foto cambia con cada foto nueva. Devuelve null si no se puede ver. */
  url(userId: string, avatarId: string): Promise<string | null> {
    let url = this.urls.get(avatarId);
    if (!url) {
      url = this.api.blob(`/users/${userId}/avatar`).then((b) => URL.createObjectURL(b)).catch(() => {
        this.urls.delete(avatarId);
        return null;
      });
      this.urls.set(avatarId, url);
    }
    return url;
  }
}

/** Recorta la imagen al cuadrado central y la reduce. Así pesa poco y pierde sus metadatos, como la ubicación. */
export async function squarePhoto(file: File): Promise<Blob> {
  const image = await createImageBitmap(file).catch(() => {
    throw new Error('No se ha podido leer la imagen. Prueba con un JPG, PNG o WebP');
  });
  const crop = Math.min(image.width, image.height);
  const canvas = document.createElement('canvas');
  canvas.width = canvas.height = Math.min(SIDE, crop);
  const context = canvas.getContext('2d')!;
  context.fillStyle = '#fff';
  context.fillRect(0, 0, canvas.width, canvas.height);
  context.drawImage(image, (image.width - crop) / 2, (image.height - crop) / 2, crop, crop, 0, 0, canvas.width, canvas.height);
  image.close();
  return new Promise((resolve, reject) =>
    canvas.toBlob((b) => (b ? resolve(b) : reject(new Error('No se ha podido preparar la imagen'))), 'image/jpeg', 0.88));
}
