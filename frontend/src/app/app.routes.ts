import { inject } from '@angular/core';
import { CanActivateFn, Router, Routes } from '@angular/router';
import { Session } from './core/session';

const loggedIn: CanActivateFn = () => inject(Session).loggedIn() || inject(Router).parseUrl('/acceso');
const loggedOut: CanActivateFn = () => !inject(Session).loggedIn() || inject(Router).parseUrl('/inicio');
/** Solo oculta la pantalla: la API comprueba el rol en cada petición. */
const admin: CanActivateFn = () => inject(Session).user()?.role === 'ADMIN' || inject(Router).parseUrl('/inicio');

/** Cada pantalla se descarga la primera vez que se abre. */
export const routes: Routes = [
  { path: 'acceso', canActivate: [loggedOut], loadComponent: () => import('./pages/auth.page').then((m) => m.AuthPage) },
  {
    path: '',
    canActivate: [loggedIn],
    loadComponent: () => import('./layout/shell').then((m) => m.Shell),
    children: [
      { path: 'inicio', title: 'Inicio · Devown', loadComponent: () => import('./pages/feed.page').then((m) => m.FeedPage) },
      { path: 'oportunidades', title: 'Oportunidades · Devown', loadComponent: () => import('./pages/opportunities.page').then((m) => m.OpportunitiesPage) },
      { path: 'oportunidades/nueva', title: 'Publicar · Devown', loadComponent: () => import('./pages/opportunity-form.page').then((m) => m.OpportunityFormPage) },
      { path: 'oportunidades/:id/editar', title: 'Editar · Devown', loadComponent: () => import('./pages/opportunity-form.page').then((m) => m.OpportunityFormPage) },
      { path: 'oportunidades/:id', title: 'Oportunidad · Devown', loadComponent: () => import('./pages/opportunity.page').then((m) => m.OpportunityPage) },
      { path: 'profesionales', title: 'Profesionales · Devown', loadComponent: () => import('./pages/people.page').then((m) => m.PeoplePage) },
      { path: 'perfil', title: 'Mi perfil · Devown', loadComponent: () => import('./pages/profile.page').then((m) => m.ProfilePage) },
      { path: 'perfil/editar', title: 'Editar perfil · Devown', loadComponent: () => import('./pages/my-profile.page').then((m) => m.MyProfilePage) },
      { path: 'perfil/:id', title: 'Perfil · Devown', loadComponent: () => import('./pages/profile.page').then((m) => m.ProfilePage) },
      { path: 'red', title: 'Mi red · Devown', loadComponent: () => import('./pages/network.page').then((m) => m.NetworkPage) },
      { path: 'mensajes', title: 'Mensajes · Devown', loadComponent: () => import('./pages/chat.page').then((m) => m.ChatPage) },
      { path: 'mensajes/:id', title: 'Mensajes · Devown', loadComponent: () => import('./pages/chat.page').then((m) => m.ChatPage) },
      { path: 'proyectos', title: 'Mis proyectos · Devown', loadComponent: () => import('./pages/projects.page').then((m) => m.ProjectsPage) },
      { path: 'proyectos/:id', title: 'Proyecto · Devown', loadComponent: () => import('./pages/project.page').then((m) => m.ProjectPage) },
      { path: 'solicitudes', title: 'Solicitudes · Devown', loadComponent: () => import('./pages/applications.page').then((m) => m.ApplicationsPage) },
      { path: 'organizaciones', title: 'Organizaciones · Devown', loadComponent: () => import('./pages/organizations.page').then((m) => m.OrganizationsPage) },
      { path: 'organizaciones/:id', title: 'Organización · Devown', loadComponent: () => import('./pages/organization.page').then((m) => m.OrganizationPage) },
      { path: 'avisos', title: 'Avisos · Devown', loadComponent: () => import('./pages/notifications.page').then((m) => m.NotificationsPage) },
      { path: 'configuracion', title: 'Configuración · Devown', loadComponent: () => import('./pages/settings.page').then((m) => m.SettingsPage) },
      { path: 'administracion', title: 'Administración · Devown', canActivate: [admin], loadComponent: () => import('./pages/admin.page').then((m) => m.AdminPage) },
      { path: '', pathMatch: 'full', redirectTo: 'inicio' },
    ],
  },
  { path: '**', redirectTo: '' },
];
