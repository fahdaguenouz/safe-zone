  export enum UserRole {
    CLIENT = 'CLIENT',
    SELLER = 'SELLER',
    ADMIN = 'ADMIN'
  }

  export interface User {
    id?: string;
    email: string;
    firstName: string;
    lastName: string;
    username: string;
    role: UserRole;
    avatarMediaId?: string;
    createdAt?: string;
  }

  /** What everyone can see about a user. */
  export interface PublicUser {
    id: string;
    username: string;
    avatarMediaId?: string;
  }

  export interface AuthResponse {
    token: string;
    user: User;
  }