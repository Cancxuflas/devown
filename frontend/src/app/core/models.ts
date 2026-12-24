export type Visibility = 'PUBLIC' | 'CONTACTS' | 'PRIVATE';
export interface Page<T> { content: T[]; page: number; size: number; totalElements: number; totalPages: number }
export interface Person { id: string; displayName: string; headline: string | null; avatarId: string | null }
export interface PortfolioLink { title: string; url: string }
export type ConnectionType = 'GITHUB' | 'GITLAB' | 'LINKEDIN';
export type Connections = Partial<Record<ConnectionType, string>>;
export interface Me {
  id: string; email: string; displayName: string; headline: string | null; bio: string | null; location: string | null; avatarId: string | null;
  skills: string[]; portfolio: PortfolioLink[]; connections: Connections; hasCv: boolean; profileVisibility: Visibility; cvVisibility: Visibility;
  role: 'USER' | 'ADMIN'; plan: 'FREE' | 'PRO'; hasPassword: boolean;
}
export interface Auth { accessToken: string; refreshToken: string; user: Me }
export interface Profile {
  id: string; displayName: string; headline: string | null; bio: string | null; location: string | null; avatarId: string | null;
  skills: string[]; portfolio: PortfolioLink[]; connections: Connections; cvAvailable: boolean;
}
export interface Repository { name: string; description: string | null; url: string; language: string | null; stars: number; updatedAt: string }
export interface Stats { followers: number; following: number; completedProjects: number; rating: number | null; reviews: number }
export interface MyStats {
  profile: Stats; activeProjects: number; openOpportunities: number; applicationsSent: number; applicationsAccepted: number; agreedCents: number;
}
export interface Relation { following: boolean; contact: 'NONE' | 'SENT' | 'RECEIVED' | 'ACCEPTED'; blockedByMe: boolean }
export interface ContactRequest { person: Person; received: boolean }
export interface Collaborator { person: Person; projects: number; lastProject: string }
export interface HistoryItem { projectName: string; title: string; finishedAt: string; score: number | null }
export interface Review { id: string; author: Person; recipient: Person; score: number; comment: string | null; createdAt: string }
export type PostType = 'UPDATE' | 'OPPORTUNITY' | 'PROJECT';
export interface Post {
  id: string; author: Person; type: PostType; visibility: Visibility; content: string; likes: number; liked: boolean;
  comments: number; mine: boolean; createdAt: string;
}
export interface PostComment { id: string; author: Person; content: string; mine: boolean; createdAt: string }
export type ApplicationState = 'PENDING' | 'ACCEPTED' | 'REJECTED' | 'CANCELLED' | 'ENDED';
export interface Opportunity {
  id: string; title: string; description: string; sector: string | null; skills: string[]; budgetCents: number | null;
  slots: number; freeSlots: number; remote: boolean; location: string | null; dueDate: string | null;
  visibility: 'PUBLIC' | 'CONTACTS' | 'ORGANIZATION'; status: 'OPEN' | 'FILLED' | 'CLOSED' | 'REMOVED'; publisher: Person;
  organizationId: string | null; organizationName: string | null; canManage: boolean; myApplication: ApplicationState | null;
  projectId: string | null; createdAt: string; matchedSkills: string[] | null;
}
export interface Application {
  id: string; opportunityId: string; opportunityTitle: string; person: Person; kind: 'REQUEST' | 'INVITATION'; state: ApplicationState;
  message: string; portfolioUrl: string | null; roleTitle: string | null; amountCents: number | null; terms: string | null;
  canRespond: boolean; canCancel: boolean; projectId: string | null; createdAt: string;
}
export type MemberStatus = 'PENDING' | 'ACTIVE' | 'REMOVED';
export type ProjectPermission = 'TEAM_MANAGE' | 'TASKS_MANAGE' | 'DELIVERABLES_REVIEW' | 'AGREEMENTS_MANAGE';
export interface ProjectSummary {
  id: string; name: string; status: 'ACTIVE' | 'FINISHED'; dueDate: string | null; memberCount: number; totalTasks: number;
  doneTasks: number; myStatus: MemberStatus;
}
export interface ProjectMember {
  person: Person; role: 'LEAD' | 'COLLABORATOR'; title: string; permissions: ProjectPermission[]; status: MemberStatus;
}
export interface Project {
  id: string; name: string; description: string | null; status: 'ACTIVE' | 'FINISHED'; dueDate: string | null; ownerId: string;
  members: ProjectMember[]; myStatus: MemberStatus; myRole: 'LEAD' | 'COLLABORATOR' | null; myPermissions: ProjectPermission[];
  totalTasks: number; doneTasks: number;
}
export type TaskState = 'TODO' | 'IN_PROGRESS' | 'DONE';
export interface Task {
  id: string; title: string; description: string | null; assignee: Person | null; state: TaskState; dueDate: string | null; canMove: boolean;
}
export interface Deliverable {
  id: string; title: string; note: string | null; taskId: string | null; author: Person; state: 'SUBMITTED' | 'APPROVED' | 'CHANGES_REQUESTED';
  reviewComment: string | null; fileName: string | null; fileSize: number | null; createdAt: string;
}
export interface Agreement {
  id: string; person: Person; version: number; amountCents: number; terms: string | null;
  status: 'PROPOSED' | 'ACCEPTED' | 'REJECTED' | 'SUPERSEDED'; proposedBy: Person; canRespond: boolean; createdAt: string;
}
export interface Activity { id: string; actor: Person; action: string; detail: string; createdAt: string }
export interface Conversation {
  id: string; type: 'DIRECT' | 'PROJECT'; status: 'REQUEST' | 'ACTIVE' | 'DECLINED'; title: string; other: Person | null;
  projectId: string | null; lastMessage: string | null; lastMessageAt: string; unread: boolean; canRespond: boolean; canSend: boolean;
}
export interface Message { id: string; conversationId: string; sender: Person; content: string; createdAt: string }
export interface Notice { id: string; type: string; text: string; link: string; read: boolean; createdAt: string }
export type OrgPermission =
  'ORG_UPDATE' | 'MEMBERS_INVITE' | 'MEMBERS_REMOVE' | 'MEMBERS_MANAGE_ROLES' | 'OPPORTUNITIES_PUBLISH' | 'PROJECTS_MANAGE';
export interface Organization {
  id: string; name: string; description: string | null; plan: 'FREE' | 'PRO' | 'BUSINESS'; ownerId: string; myRoleName: string;
  myPermissions: OrgPermission[];
}
export interface OrgRole { id: string; name: string; permissions: OrgPermission[]; system: boolean }
export interface OrgMember { userId: string; displayName: string; headline: string | null; avatarId: string | null; roleId: string; roleName: string; status: 'ACTIVE' | 'INVITED' }
export interface OrgInvitation { organizationId: string; organizationName: string; roleName: string }
export interface Report {
  id: string; reporter: Person; targetType: string; targetOwner: Person; excerpt: string; reason: string; status: string; createdAt: string;
}
export interface AdminUser { id: string; email: string; displayName: string; role: string; status: 'ACTIVE' | 'SUSPENDED' }
