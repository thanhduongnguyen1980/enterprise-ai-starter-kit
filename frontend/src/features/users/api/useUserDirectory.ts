import { useCallback, useEffect, useState } from 'react';
import { toProblemDetail, type ProblemDetailPayload } from '../../../lib/problemDetailMapper';
import { listDesksApi, listRolesApi, listUsersApi } from './usersApi';
import type {
  AdminUserPage,
  DeskDetail,
  ListUsersParams,
  RoleSummary,
} from '../types';

export interface UseUserDirectoryResult {
  roles: RoleSummary[];
  desks: DeskDetail[];
  catalogError: ProblemDetailPayload | null;
  userPage: AdminUserPage | null;
  loading: boolean;
  error: ProblemDetailPayload | null;
  reloadUsers: () => Promise<void>;
}

export function useUserDirectory(params: ListUsersParams): UseUserDirectoryResult {
  const { query, status, roleCode, sortBy, sortDir, page, size = 20 } = params;

  const [roles, setRoles] = useState<RoleSummary[]>([]);
  const [desks, setDesks] = useState<DeskDetail[]>([]);
  const [catalogError, setCatalogError] = useState<ProblemDetailPayload | null>(null);

  const [userPage, setUserPage] = useState<AdminUserPage | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<ProblemDetailPayload | null>(null);

  const loadCatalogs = useCallback(async () => {
    setCatalogError(null);
    try {
      const [rolesData, desksData] = await Promise.all([listRolesApi(), listDesksApi()]);
      setRoles(rolesData);
      setDesks(desksData);
    } catch (err) {
      setCatalogError(
        toProblemDetail(
          err,
          'Unable to Load Reference Catalogs',
          'Role or desk reference data could not be loaded. Reload the page to retry.',
          '/api/v1/users/roles',
        ),
      );
    }
  }, []);

  const reloadUsers = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const result = await listUsersApi({
        query,
        status,
        roleCode,
        sortBy,
        sortDir,
        page,
        size,
      });
      setUserPage(result);
    } catch (err) {
      setError(
        toProblemDetail(
          err,
          'Unable to Load Users',
          'Could not reach the user management service.',
          '/api/v1/users',
        ),
      );
    } finally {
      setLoading(false);
    }
  }, [page, query, roleCode, size, sortBy, sortDir, status]);

  useEffect(() => {
    void loadCatalogs();
  }, [loadCatalogs]);

  useEffect(() => {
    void reloadUsers();
  }, [reloadUsers]);

  return {
    roles,
    desks,
    catalogError,
    userPage,
    loading,
    error,
    reloadUsers,
  };
}
