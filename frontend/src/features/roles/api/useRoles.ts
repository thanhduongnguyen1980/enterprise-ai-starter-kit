import { useCallback, useEffect, useRef, useState } from 'react';
import { toProblemDetail, type ProblemDetailPayload } from '../../../lib/problemDetailMapper';
import type { PermissionItem, RoleDetail, RoleSummary } from '../types';
import { getRoleApi, listDynamicRolesApi, listPermissionsApi } from './rolesApi';

export function useRoles() {
  const [roles, setRoles] = useState<RoleSummary[]>([]);
  const [permissions, setPermissions] = useState<PermissionItem[]>([]);
  const [selectedRoleId, setSelectedRoleId] = useState<string | null>(null);
  const [selectedRole, setSelectedRole] = useState<RoleDetail | null>(null);
  const [loading, setLoading] = useState(true);
  const [detailLoading, setDetailLoading] = useState(false);
  const [error, setError] = useState<ProblemDetailPayload | null>(null);

  const detailRequestSeqRef = useRef(0);

  const loadRoleDetail = useCallback(async (roleId: string) => {
    const requestSeq = detailRequestSeqRef.current + 1;
    detailRequestSeqRef.current = requestSeq;
    setDetailLoading(true);
    try {
      const detail = await getRoleApi(roleId);
      if (detailRequestSeqRef.current === requestSeq) {
        setSelectedRole(detail);
      }
    } catch (err) {
      if (detailRequestSeqRef.current === requestSeq) {
        setError(
          toProblemDetail(
            err,
            'Role Load Failed',
            'Could not load selected role details.',
            `/api/v1/roles/${roleId}`,
          ),
        );
      }
    } finally {
      if (detailRequestSeqRef.current === requestSeq) {
        setDetailLoading(false);
      }
    }
  }, []);

  const reload = useCallback(
    async (preferredRoleId?: string | null) => {
      setLoading(true);
      setError(null);
      try {
        const [roleList, permList] = await Promise.all([
          listDynamicRolesApi(),
          listPermissionsApi(false),
        ]);
        setRoles(roleList);
        setPermissions(permList);

        const nextId =
          preferredRoleId ??
          (selectedRoleId && roleList.some((r) => r.roleId === selectedRoleId)
            ? selectedRoleId
            : roleList[0]?.roleId ?? null);

        setSelectedRoleId(nextId);
        if (nextId) {
          await loadRoleDetail(nextId);
        } else {
          setSelectedRole(null);
        }
      } catch (err) {
        setError(
          toProblemDetail(
            err,
            'Roles Catalog Load Failed',
            'Could not load RBAC roles and permission catalog.',
            '/api/v1/roles',
          ),
        );
      } finally {
        setLoading(false);
      }
    },
    [loadRoleDetail, selectedRoleId],
  );

  useEffect(() => {
    void reload();
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, []);

  const selectRole = useCallback(
    (roleId: string) => {
      setSelectedRoleId(roleId);
      setError(null);
      void loadRoleDetail(roleId);
    },
    [loadRoleDetail],
  );

  return {
    roles,
    permissions,
    selectedRoleId,
    selectedRole,
    setSelectedRole,
    loading,
    detailLoading,
    error,
    setError,
    selectRole,
    reload,
  };
}
