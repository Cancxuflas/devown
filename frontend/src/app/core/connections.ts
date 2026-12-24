import { logoGithub, logoGitlab, logoLinkedin } from 'ionicons/icons';
import { ConnectionType } from './models';

/** Sitios que se pueden enlazar desde el perfil, en el orden en que se muestran. */
export const CONNECTIONS: { type: ConnectionType; name: string; icon: string; example: string }[] = [
  { type: 'GITHUB', name: 'GitHub', icon: logoGithub, example: 'https://github.com/tu-usuario' },
  { type: 'GITLAB', name: 'GitLab', icon: logoGitlab, example: 'https://gitlab.com/tu-usuario' },
  { type: 'LINKEDIN', name: 'LinkedIn', icon: logoLinkedin, example: 'https://www.linkedin.com/in/tu-usuario' },
];
