import type { components } from '../../api/generated/tfx-v1';

export type LoginRequest = components['schemas']['LoginRequest'];
export type LoginResponse = components['schemas']['LoginResponse'];
export type ChangePasswordRequest = components['schemas']['ChangePasswordRequest'];
export type UserProfile = components['schemas']['UserProfileResponse'];
export type DeskSummary = components['schemas']['DeskSummary'];
export type UserSession = components['schemas']['UserSessionResponse'];

export type AuthStatus = 'initializing' | 'authenticated' | 'unauthenticated';
