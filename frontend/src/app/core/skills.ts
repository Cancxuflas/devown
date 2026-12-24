/** Una por línea: nombre y, tras los dos puntos, otras formas de escribirlo. Se guarda el nombre en minúsculas. */
const CATALOG = `
JavaScript: js, ecmascript, java script
TypeScript: ts
Java
Python: py
C#: csharp, c sharp
C++: cpp
C
PHP
Go: golang
Rust
Kotlin
Swift
Dart
Ruby
R
Scala
SQL
Bash: shell
HTML: html5
CSS: css3
Sass: scss
Tailwind CSS: tailwind
Bootstrap
Angular: angularjs
React: reactjs
Vue: vuejs
Svelte
Next.js: next
Nuxt
Astro
jQuery
RxJS
Redux
Vite
Webpack
Accesibilidad web: accesibilidad, a11y, wcag
Node.js: node
Express: expressjs
NestJS: nest
Spring
Spring Boot: springboot
Hibernate: jpa
Django
Flask
FastAPI
Laravel
Symfony
.NET: dotnet, asp.net, net core
Ruby on Rails: rails, ror
GraphQL
APIs REST: rest, api, api rest, rest api
WebSocket: websockets
Microservicios: microservices
Android
iOS
Ionic
Flutter
React Native
Capacitor
Jetpack Compose
SwiftUI
MongoDB: mongo
MySQL
PostgreSQL: postgres
MariaDB
SQL Server: mssql
Oracle: oracle database
SQLite
Redis
Firebase: firestore
Supabase
Elasticsearch: elastic
Docker
Kubernetes: k8s
AWS: amazon web services
Azure
Google Cloud: gcp
Linux
Git: github, gitlab
Jenkins
GitHub Actions
Terraform
Ansible
Nginx
CI/CD: integración continua
DevOps
Ciberseguridad: seguridad, security
Redes
JUnit
Jest
Cypress
Playwright
Selenium
Testing: qa, pruebas
Machine learning: ml, aprendizaje automático
Inteligencia artificial: ia, ai
Ciencia de datos: data science
Análisis de datos: data analysis
TensorFlow
PyTorch
Pandas
Power BI: powerbi
Excel
Unity
Unreal Engine: unreal
Blender
WordPress
Shopify
WooCommerce
PrestaShop
Figma
Diseño
Diseño gráfico
UX: diseño ux, experiencia de usuario
UI: diseño ui, interfaces
Photoshop
Illustrator
InDesign
After Effects
Premiere: premiere pro
Edición de vídeo: edición de video, video
Fotografía
Ilustración
Animación
Branding: identidad visual, marca
Marketing: marketing digital
SEO: posicionamiento
SEM: google ads
Redes sociales: social media, community manager
Copywriting
Redacción
Traducción
Producto: product manager
Gestión
Gestión de proyectos: project management
Scrum: agile
Kanban
Jira
Ventas
Atención al cliente
Finanzas
`;

export interface Skill { value: string; name: string; keys: string[] }

/** Para comparar: sin mayúsculas, acentos, espacios, puntos ni guiones. */
function fold(text: string): string {
  return text.toLowerCase().normalize('NFD').replace(/[\u0300-\u036f\s._-]/g, '');
}

const SKILLS: Skill[] = CATALOG.trim().split('\n').map((line) => {
  const [name, others = ''] = line.split(/:\s*/);
  return { value: name.toLowerCase(), name, keys: [name, ...others.split(',')].map(fold).filter(Boolean) };
});
const BY_KEY = new Map(SKILLS.flatMap((s) => s.keys.map((k) => [k, s] as const)));
const BY_VALUE = new Map(SKILLS.map((s) => [s.value, s]));

/** La de la lista que corresponde a lo escrito («js» es JavaScript), si la hay. */
export function knownSkill(text: string): Skill | undefined {
  return BY_KEY.get(fold(text));
}

/** Valor que se guarda: el de la lista o, si no está, lo escrito en minúsculas. */
export function skillValue(text: string): string {
  return knownSkill(text)?.value ?? text.trim().replace(/\s+/g, ' ').toLowerCase();
}

export function skillName(value: string): string {
  return BY_VALUE.get(value)?.name ?? value;
}

/** Primero la exacta, luego las que empiezan así y al final las que lo contienen. */
export function searchSkills(text: string): Skill[] {
  const wanted = fold(text);
  if (!wanted) return SKILLS;
  const rank = (s: Skill) => Math.min(...s.keys.map((k) => (k === wanted ? 0 : k.startsWith(wanted) ? 1 : k.includes(wanted) ? 2 : 9)));
  return SKILLS.map((s) => ({ s, r: rank(s) })).filter((x) => x.r < 9).sort((a, b) => a.r - b.r).map((x) => x.s);
}
