import { HttpErrorResponse } from '@angular/common/http';
import { Injectable, inject, signal } from '@angular/core';
import { AlertController, ToastController } from '@ionic/angular';

const THEME = 'devown.theme';

/** Avisos, confirmaciones y tema. */
@Injectable({ providedIn: 'root' })
export class Ui {
  private readonly toasts = inject(ToastController);
  private readonly alerts = inject(AlertController);
  readonly dark = signal(localStorage.getItem(THEME) === 'dark');

  constructor() {
    this.applyTheme();
  }

  setDark(dark: boolean): void {
    this.dark.set(dark);
    localStorage.setItem(THEME, dark ? 'dark' : 'light');
    this.applyTheme();
  }

  async toast(message: string, error = false): Promise<void> {
    const toast = await this.toasts.create({ message, duration: error ? 4500 : 2500, position: 'top', color: error ? 'danger' : 'dark' });
    await toast.present();
  }

  /** Ejecuta una acción y muestra el error de la API si falla. Devuelve si ha ido bien. */
  async run(action: () => Promise<unknown>, success?: string): Promise<boolean> {
    try {
      await action();
      if (success) this.toast(success);
      return true;
    } catch (e) {
      this.toast(this.message(e), true);
      return false;
    }
  }

  message(e: unknown): string {
    if (e instanceof HttpErrorResponse) {
      if (e.status === 0) return 'No hay conexión con el servidor';
      const details = e.error?.details as { field: string; message: string }[] | null;
      if (details?.length) return details.map((d) => `${d.field}: ${d.message}`).join('. ');
      return e.error?.message ?? 'Ha ocurrido un error';
    }
    return e instanceof Error ? e.message : 'Ha ocurrido un error';
  }

  async confirm(header: string, message: string, action = 'Continuar'): Promise<boolean> {
    const alert = await this.alerts.create({
      header, message, buttons: [{ text: 'Cancelar', role: 'cancel' }, { text: action, role: 'confirm' }],
    });
    await alert.present();
    return (await alert.onDidDismiss()).role === 'confirm';
  }

  /** Pide un texto. Devuelve null si se cancela o se deja vacío. */
  async prompt(header: string, placeholder: string, action = 'Enviar', required = true): Promise<string | null> {
    const alert = await this.alerts.create({
      header,
      inputs: [{ name: 'text', type: 'textarea', placeholder, attributes: { maxlength: 1000 } }],
      buttons: [{ text: 'Cancelar', role: 'cancel' }, { text: action, role: 'confirm' }],
    });
    await alert.present();
    const { role, data } = await alert.onDidDismiss();
    const text = (data?.values?.text ?? '').trim();
    return role !== 'confirm' || (required && !text) ? null : text;
  }

  /** Pide una confirmación escrita. Devuelve null si se cancela. */
  async ask(header: string, message: string, type: 'password' | 'text', placeholder: string, action: string): Promise<string | null> {
    const alert = await this.alerts.create({
      header, message, inputs: [{ name: 'value', type, placeholder, attributes: { autocomplete: type === 'password' ? 'current-password' : 'off' } }],
      buttons: [{ text: 'Cancelar', role: 'cancel' }, { text: action, role: 'confirm' }],
    });
    await alert.present();
    const { role, data } = await alert.onDidDismiss();
    return role === 'confirm' ? (data?.values?.value ?? '') : null;
  }

  private applyTheme(): void {
    document.documentElement.classList.toggle('dark', this.dark());
  }
}
