import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Capacitor } from '@capacitor/core';
import { firstValueFrom } from 'rxjs';
import { environment } from '../../environments/environment';

export const SERVER = environment.apiUrl;
export const API = `${SERVER}/api/v1`;

const MAX_UPLOAD = 4 * 1024 * 1024;

/** Se comprueba antes de enviar: Vercel corta las peticiones de más de 4,5 MB sin llegar a la API. */
export function checkUpload(file: File): void {
  if (file.size > MAX_UPLOAD) throw new Error('El archivo supera el límite de 4 MB');
}

type Query = Record<string, string | number | boolean | null | undefined>;

/** Cliente de la API. Los parámetros vacíos no se envían. */
@Injectable({ providedIn: 'root' })
export class Api {
  private readonly http = inject(HttpClient);

  get<T>(path: string, query: Query = {}): Promise<T> {
    let params = new HttpParams();
    for (const [key, value] of Object.entries(query)) {
      if (value !== null && value !== undefined && value !== '') params = params.set(key, value);
    }
    return firstValueFrom(this.http.get<T>(API + path, { params }));
  }

  post<T = void>(path: string, body: unknown = null): Promise<T> {
    return firstValueFrom(this.http.post<T>(API + path, body));
  }

  put<T = void>(path: string, body: unknown): Promise<T> {
    return firstValueFrom(this.http.put<T>(API + path, body));
  }

  patch<T = void>(path: string, body: unknown): Promise<T> {
    return firstValueFrom(this.http.patch<T>(API + path, body));
  }

  delete<T = void>(path: string): Promise<T> {
    return firstValueFrom(this.http.delete<T>(API + path));
  }

  blob(path: string): Promise<Blob> {
    return firstValueFrom(this.http.get(API + path, { responseType: 'blob' }));
  }

  /** Los archivos son privados: se piden con el token y no con un enlace. */
  async download(path: string, fileName: string): Promise<void> {
    const blob = await this.blob(path);
    if (Capacitor.isNativePlatform()) {
      const [{ Filesystem, Directory }, { Share }] = await Promise.all([import('@capacitor/filesystem'), import('@capacitor/share')]);
      const data = await new Promise<string>((resolve, reject) => {
        const reader = new FileReader();
        reader.onload = () => resolve((reader.result as string).split(',')[1]);
        reader.onerror = () => reject(reader.error);
        reader.readAsDataURL(blob);
      });
      const { uri } = await Filesystem.writeFile({ path: fileName, data, directory: Directory.Cache });
      await Share.share({ title: fileName, url: uri });
      return;
    }
    const url = URL.createObjectURL(blob);
    const a = document.createElement('a');
    a.href = url;
    a.download = fileName;
    a.click();
    setTimeout(() => URL.revokeObjectURL(url), 1000);
  }
}
