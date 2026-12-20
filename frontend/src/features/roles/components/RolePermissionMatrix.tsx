import {
  Accordion,
  AccordionHeader,
  AccordionItem,
  AccordionPanel,
  Button as FluentButton,
  Checkbox,
  Input as FluentInput,
  Tab,
  TabList,
  Table,
  TableBody,
  TableCell,
  TableHeader,
  TableHeaderCell,
  TableRow,
  Tag,
  makeStyles,
  mergeClasses,
  tokens,
} from '@fluentui/react-components';
import {
  ArrowReset20Regular,
  Dismiss16Regular,
  Grid16Regular,
  List16Regular,
  Save20Regular,
  Search16Regular,
  ShieldKeyhole16Regular,
} from '@fluentui/react-icons';
import { useEffect, useMemo, useState, type FormEvent } from 'react';
import { Button } from '../../../components/ui/Button';
import { useFlatTableStyles } from '../../../components/ui/flatTableStyles';
import { Input } from '../../../components/ui/Input';
import { StatusBanner } from '../../../components/ui/StatusBanner';
import {
  createClientValidationProblem,
  toProblemDetail,
  type ProblemDetailPayload,
} from '../../../lib/problemDetailMapper';
import { updateRolePermissionsApi } from '../api/rolesApi';
import {
  SYSTEM_ADMIN_REQUIRED_FLOOR,
  WRITE_ACTIONS,
  type PermissionItem,
  type RoleDetail,
  type UpdateRolePermissionsResponse,
} from '../types';

export interface RolePermissionMatrixProps {
  role: RoleDetail;
  permissions: PermissionItem[];
  canUpdatePermissions: boolean;
  onError: (problem: ProblemDetailPayload | null) => void;
  onSaved: (response: UpdateRolePermissionsResponse) => void;
}

type ViewMode = 'matrix' | 'grouped';
type FilterMode = 'all' | 'granted' | 'changed';

const ACTION_ORDER: readonly string[] = [
  'READ',
  'GLOBAL_READ',
  'CREATE',
  'UPDATE',
  'APPROVE',
  'CANCEL',
  'DELETE',
];

function formatActionLabel(action: string): string {
  switch (action) {
    case 'READ':
      return 'Read';
    case 'GLOBAL_READ':
      return 'Global read';
    case 'CREATE':
      return 'Create';
    case 'UPDATE':
      return 'Update';
    case 'APPROVE':
      return 'Approve';
    case 'CANCEL':
      return 'Cancel';
    case 'DELETE':
      return 'Delete';
    default: {
      const normalized = action.replace(/_/g, ' ').toLowerCase();
      return normalized.charAt(0).toUpperCase() + normalized.slice(1);
    }
  }
}

const useStyles = makeStyles({
  permRow: {
    borderLeftWidth: '2px',
    borderLeftStyle: 'solid',
    borderLeftColor: 'transparent',
    backgroundColor: tokens.colorNeutralBackground1,
    ':hover': {
      backgroundColor: tokens.colorSubtleBackgroundHover,
    },
  },
  permRowChecked: {
    borderLeftColor: tokens.colorBrandStroke1,
    backgroundColor: tokens.colorNeutralBackground2,
  },
  permRowChanged: {
    borderLeftColor: tokens.colorPaletteMarigoldBorderActive,
  },
  matrixCell: {
    verticalAlign: 'top',
    paddingTop: '8px',
    paddingBottom: '8px',
  },
  matrixRow: {
    ':hover': {
      backgroundColor: tokens.colorNeutralBackground2,
    },
  },
  stickyFooter: {
    backgroundColor: tokens.colorNeutralBackground1,
  },
});

export function RolePermissionMatrix({
  role,
  permissions,
  canUpdatePermissions,
  onError,
  onSaved,
}: RolePermissionMatrixProps) {
  const styles = useStyles();
  const tableStyles = useFlatTableStyles();
  const [selectedCodes, setSelectedCodes] = useState<string[]>(role.authorities);
  const [reason, setReason] = useState('');
  const [saving, setSaving] = useState(false);
  const [viewMode, setViewMode] = useState<ViewMode>('matrix');
  const [filterMode, setFilterMode] = useState<FilterMode>('all');
  const [searchQuery, setSearchQuery] = useState('');
  const [openResources, setOpenResources] = useState<string[]>([]);

  const baselineSet = useMemo(() => new Set(role.authorities), [role.authorities]);
  const selectedSet = useMemo(() => new Set(selectedCodes), [selectedCodes]);

  // Reset local editor state and auto-expand groups with granted permissions when switching roles
  useEffect(() => {
    setSelectedCodes(role.authorities);
    setReason('');
    setSearchQuery('');
    setFilterMode('all');
    const roleAuthSet = new Set(role.authorities);
    const grantedResources = new Set<string>();
    for (const perm of permissions) {
      if (roleAuthSet.has(perm.code)) {
        grantedResources.add(perm.resource);
      }
    }
    setOpenResources(Array.from(grantedResources));
  }, [role.roleId, role.version, role.authorities, permissions]);

  const { addedCount, removedCount } = useMemo(() => {
    let added = 0;
    let removed = 0;
    for (const code of selectedSet) {
      if (!baselineSet.has(code)) {
        added += 1;
      }
    }
    for (const code of baselineSet) {
      if (!selectedSet.has(code)) {
        removed += 1;
      }
    }
    return { addedCount: added, removedCount: removed };
  }, [baselineSet, selectedSet]);

  const changedCount = addedCount + removedCount;
  const hasChanges = changedCount > 0;

  // Ordered distinct action columns derived from the live catalog
  const actionColumns = useMemo(() => {
    const unique = new Set<string>();
    for (const perm of permissions) {
      unique.add(perm.action);
    }
    const ordered: string[] = [];
    for (const action of ACTION_ORDER) {
      if (unique.has(action)) {
        ordered.push(action);
        unique.delete(action);
      }
    }
    return [...ordered, ...Array.from(unique).sort()];
  }, [permissions]);

  // Filter catalog by search term and quick filter tab
  const filteredPermissions = useMemo(() => {
    const normalizedQuery = searchQuery.trim().toLowerCase();
    return permissions.filter((perm) => {
      if (filterMode === 'granted' && !selectedSet.has(perm.code)) {
        return false;
      }
      if (filterMode === 'changed' && selectedSet.has(perm.code) === baselineSet.has(perm.code)) {
        return false;
      }
      if (!normalizedQuery) {
        return true;
      }
      return (
        perm.code.toLowerCase().includes(normalizedQuery) ||
        perm.resource.toLowerCase().includes(normalizedQuery) ||
        perm.action.toLowerCase().includes(normalizedQuery) ||
        perm.scope.toLowerCase().includes(normalizedQuery) ||
        perm.description.toLowerCase().includes(normalizedQuery)
      );
    });
  }, [permissions, searchQuery, filterMode, selectedSet, baselineSet]);

  // Totals per resource across the full catalog for accurate "(granted/total)" badges
  const resourceTotals = useMemo(() => {
    const counts = new Map<string, { total: number; granted: number; added: number; removed: number }>();
    for (const perm of permissions) {
      const current = counts.get(perm.resource) ?? { total: 0, granted: 0, added: 0, removed: 0 };
      current.total += 1;
      const isSelected = selectedSet.has(perm.code);
      const wasGranted = baselineSet.has(perm.code);
      if (isSelected) current.granted += 1;
      if (isSelected && !wasGranted) current.added += 1;
      if (!isSelected && wasGranted) current.removed += 1;
      counts.set(perm.resource, current);
    }
    return counts;
  }, [permissions, selectedSet, baselineSet]);

  const groupedByResource = useMemo(() => {
    const groups = new Map<string, PermissionItem[]>();
    for (const perm of filteredPermissions) {
      const list = groups.get(perm.resource) ?? [];
      list.push(perm);
      groups.set(perm.resource, list);
    }
    return Array.from(groups.entries());
  }, [filteredPermissions]);

  const matrixRows = useMemo(() => {
    const rows = new Map<string, Map<string, PermissionItem[]>>();
    for (const perm of filteredPermissions) {
      const byAction = rows.get(perm.resource) ?? new Map<string, PermissionItem[]>();
      const cellItems = byAction.get(perm.action) ?? [];
      cellItems.push(perm);
      byAction.set(perm.action, cellItems);
      rows.set(perm.resource, byAction);
    }
    return Array.from(rows.entries());
  }, [filteredPermissions]);

  // Auto-expand all matching groups while actively searching or filtering
  const isFiltering = searchQuery.trim().length > 0 || filterMode !== 'all';
  const effectiveOpenResources = isFiltering
    ? groupedByResource.map(([resource]) => resource)
    : openResources;

  function isPermissionLocked(perm: PermissionItem): boolean {
    if (!canUpdatePermissions || saving) {
      return true;
    }
    if (role.permissionPolicy === 'LOCKED_CORE_ADMIN') {
      if (SYSTEM_ADMIN_REQUIRED_FLOOR.has(perm.code) || perm.resource === 'FX_DEAL') {
        return true;
      }
    }
    if (role.permissionPolicy === 'LOCKED_READ_ONLY' && WRITE_ACTIONS.has(perm.action)) {
      return true;
    }
    return false;
  }

  function togglePermission(code: string) {
    setSelectedCodes((prev) =>
      prev.includes(code) ? prev.filter((item) => item !== code) : [...prev, code],
    );
  }

  function clearFilters() {
    setSearchQuery('');
    setFilterMode('all');
  }

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    onError(null);

    if (reason.trim().length < 3) {
      onError(
        createClientValidationProblem(
          'Provide an audit reason (minimum 3 characters) before saving role permissions.',
          `/api/v1/roles/${role.roleId}/permissions`,
        ),
      );
      return;
    }

    setSaving(true);
    try {
      const response = await updateRolePermissionsApi(role.roleId, {
        permissionCodes: [...selectedCodes].sort(),
        reason: reason.trim(),
        expectedVersion: role.version,
      });
      setReason('');
      onSaved(response);
    } catch (err) {
      onError(
        toProblemDetail(
          err,
          'Permission Update Failed',
          'Could not save role permissions. Verify SoD rules and connectivity.',
          `/api/v1/roles/${role.roleId}/permissions`,
        ),
      );
    } finally {
      setSaving(false);
    }
  }

  return (
    <form onSubmit={handleSubmit} className="space-y-4" noValidate>
      {canUpdatePermissions && role.activeSessionCount > 0 && (
        <StatusBanner tone="warning" role="note" className="text-xs">
          <span className="font-semibold">Immediate Session Revocation Impact:</span> Saving
          permission changes on <code className="font-mono font-semibold">{role.code}</code> will
          immediately revoke{' '}
          <span className="font-semibold tabular-nums">{role.activeSessionCount}</span> active
          session(s) across{' '}
          <span className="font-semibold tabular-nums">{role.assignedUserCount}</span> assigned
          user(s) so stale JWTs cannot retain outdated privileges.
        </StatusBanner>
      )}

      {/* Search, Quick Filter & View Toggle Toolbar */}
      <div className="space-y-2 border-y border-stroke bg-surface-subtle px-3 py-2.5">
        <div className="flex flex-wrap items-center justify-between gap-2">
          <div className="min-w-[200px] flex-1">
            <FluentInput
              size="small"
              className="w-full"
              aria-label="Filter permissions"
              placeholder="Search code, resource, action, or description..."
              value={searchQuery}
              onChange={(_ev, data) => setSearchQuery(data.value)}
              contentBefore={<Search16Regular aria-hidden="true" />}
              contentAfter={
                searchQuery ? (
                  <FluentButton
                    type="button"
                    appearance="transparent"
                    size="small"
                    aria-label="Clear permission search"
                    icon={<Dismiss16Regular />}
                    onClick={() => setSearchQuery('')}
                  />
                ) : undefined
              }
            />
          </div>

          <div className="flex flex-wrap items-center gap-1.5">
            {viewMode === 'grouped' && !isFiltering && groupedByResource.length > 0 && (
              <>
                <FluentButton
                  type="button"
                  size="small"
                  appearance="subtle"
                  onClick={() => setOpenResources(groupedByResource.map(([resource]) => resource))}
                >
                  Expand all
                </FluentButton>
                <FluentButton
                  type="button"
                  size="small"
                  appearance="subtle"
                  onClick={() => setOpenResources([])}
                >
                  Collapse all
                </FluentButton>
              </>
            )}
            <FluentButton
              type="button"
              size="small"
              appearance={viewMode === 'matrix' ? 'primary' : 'secondary'}
              icon={<Grid16Regular />}
              aria-pressed={viewMode === 'matrix'}
              onClick={() => setViewMode('matrix')}
            >
              Matrix
            </FluentButton>
            <FluentButton
              type="button"
              size="small"
              appearance={viewMode === 'grouped' ? 'primary' : 'secondary'}
              icon={<List16Regular />}
              aria-pressed={viewMode === 'grouped'}
              onClick={() => setViewMode('grouped')}
            >
              Grouped
            </FluentButton>
          </div>
        </div>

        <div className="flex flex-wrap items-center justify-between gap-2">
          <TabList
            size="small"
            selectedValue={filterMode}
            onTabSelect={(_ev, data) => {
              if (data.value === 'all' || data.value === 'granted' || data.value === 'changed') {
                setFilterMode(data.value);
              }
            }}
          >
            <Tab value="all" className="tabular-nums">
              {`All (${permissions.length})`}
            </Tab>
            <Tab value="granted" className="tabular-nums">
              {`Granted (${selectedCodes.length})`}
            </Tab>
            <Tab value="changed" className="tabular-nums">
              {`Changed (${changedCount})`}
            </Tab>
          </TabList>

          {isFiltering && (
            <span className="text-[11px] text-ink-muted tabular-nums">
              Showing {filteredPermissions.length} of {permissions.length}
            </span>
          )}
        </div>
      </div>

      {/* Empty Filter State */}
      {filteredPermissions.length === 0 ? (
        <div className="border-y border-stroke py-8 text-center text-xs text-ink-muted">
          <p>No permissions match the current search or filter.</p>
          {isFiltering && (
            <div className="mt-2">
              <FluentButton type="button" size="small" appearance="secondary" onClick={clearFilters}>
                Clear filters
              </FluentButton>
            </div>
          )}
        </div>
      ) : viewMode === 'matrix' ? (
        /* View C: Compact 2D Resource x Action Matrix */
        <div className="w-full max-w-full overflow-x-auto border-y border-stroke pb-1">
          <Table size="small" className={tableStyles.table} aria-label="Role permission matrix">
            <TableHeader>
              <TableRow>
                <TableHeaderCell>Resource</TableHeaderCell>
                {actionColumns.map((action) => (
                  <TableHeaderCell key={action}>{formatActionLabel(action)}</TableHeaderCell>
                ))}
              </TableRow>
            </TableHeader>
            <TableBody>
              {matrixRows.map(([resource, byAction]) => {
                const stats = resourceTotals.get(resource);
                return (
                  <TableRow key={resource} className={styles.matrixRow}>
                    <TableCell className={styles.matrixCell}>
                      <div className="flex flex-col gap-0.5 whitespace-nowrap">
                        <span className="font-mono text-xs font-semibold text-ink">{resource}</span>
                        <span className="text-[11px] tabular-nums text-ink-muted">
                          {stats ? `${stats.granted}/${stats.total}` : '0/0'}
                        </span>
                        {stats && (stats.added > 0 || stats.removed > 0) && (
                          <div className="flex items-center gap-1 text-[10px] font-medium tabular-nums">
                            {stats.added > 0 && (
                              <span className="text-status-success-fg">+{stats.added}</span>
                            )}
                            {stats.removed > 0 && (
                              <span className="text-status-danger-fg">-{stats.removed}</span>
                            )}
                          </div>
                        )}
                      </div>
                    </TableCell>
                    {actionColumns.map((action) => {
                      const cellItems = byAction.get(action);
                      if (!cellItems || cellItems.length === 0) {
                        return (
                          <TableCell key={action} className={styles.matrixCell}>
                            <span className="text-xs text-ink-subtle">—</span>
                          </TableCell>
                        );
                      }
                      return (
                        <TableCell key={action} className={styles.matrixCell}>
                          <div className="flex flex-col gap-1">
                            {cellItems.map((perm) => {
                              const checked = selectedSet.has(perm.code);
                              const changed = checked !== baselineSet.has(perm.code);
                              const locked = isPermissionLocked(perm);
                              return (
                                <div
                                  key={perm.permissionId}
                                  title={perm.description}
                                  className={mergeClasses(
                                    'border-l-2 border-transparent pl-1',
                                    changed && styles.permRowChanged,
                                    locked && 'opacity-75',
                                  )}
                                >
                                  <Checkbox
                                    size="medium"
                                    checked={checked}
                                    disabled={locked}
                                    onChange={() => togglePermission(perm.code)}
                                    label={
                                      <span className="flex flex-wrap items-center gap-1 whitespace-nowrap font-mono text-[11px] text-ink">
                                        <span>{perm.code}</span>
                                        {perm.scope === 'DESK' && (
                                          <Tag size="extra-small" appearance="outline">
                                            DESK
                                          </Tag>
                                        )}
                                        {perm.sensitive && (
                                          <ShieldKeyhole16Regular
                                            aria-label="Sensitive permission"
                                            className="shrink-0 text-status-warning-fg"
                                          />
                                        )}
                                      </span>
                                    }
                                  />
                                </div>
                              );
                            })}
                          </div>
                        </TableCell>
                      );
                    })}
                  </TableRow>
                );
              })}
            </TableBody>
          </Table>
        </div>
      ) : (
        /* View A: Collapsible Accordion Grouped List with Full Descriptions */
        <Accordion
          multiple
          collapsible
          openItems={effectiveOpenResources}
          onToggle={(_ev, data) => {
            if (!isFiltering) {
              setOpenResources(data.openItems.map(String));
            }
          }}
          className="divide-y divide-stroke border-y border-stroke"
        >
          {groupedByResource.map(([resource, items]) => {
            const stats = resourceTotals.get(resource);
            return (
              <AccordionItem key={resource} value={resource}>
                <AccordionHeader size="small">
                  <div className="flex flex-wrap items-center gap-2 text-xs">
                    <span className="font-mono font-semibold text-ink">{resource}</span>
                    <span className="font-normal tabular-nums text-ink-muted">
                      ({stats ? `${stats.granted}/${stats.total}` : `${items.length}`})
                    </span>
                    {stats && stats.added > 0 && (
                      <span className="text-[11px] font-medium tabular-nums text-status-success-fg">
                        +{stats.added} added
                      </span>
                    )}
                    {stats && stats.removed > 0 && (
                      <span className="text-[11px] font-medium tabular-nums text-status-danger-fg">
                        -{stats.removed} removed
                      </span>
                    )}
                  </div>
                </AccordionHeader>
                <AccordionPanel className="px-0 pb-1 pt-0">
                  <div className="divide-y divide-stroke border-t border-stroke">
                    {items.map((perm) => {
                      const checked = selectedSet.has(perm.code);
                      const changed = checked !== baselineSet.has(perm.code);
                      const locked = isPermissionLocked(perm);
                      return (
                        <div
                          key={perm.permissionId}
                          className={mergeClasses(
                            'flex items-start px-2.5 py-2 text-xs transition-colors',
                            styles.permRow,
                            checked && styles.permRowChecked,
                            changed && styles.permRowChanged,
                            locked && 'opacity-75',
                          )}
                        >
                          <Checkbox
                            checked={checked}
                            disabled={locked}
                            onChange={() => togglePermission(perm.code)}
                            label={
                              <div className="min-w-0 flex-1 break-words">
                                <div className="flex flex-wrap items-center gap-x-2 gap-y-0.5">
                                  <span className="font-mono font-semibold text-ink">
                                    {perm.code}
                                  </span>
                                  <span className="font-mono text-[11px] text-ink-muted">
                                    {perm.scope}
                                  </span>
                                  {perm.sensitive && (
                                    <span className="inline-flex items-center gap-1 text-[11px] font-medium text-status-warning-fg">
                                      <ShieldKeyhole16Regular aria-hidden="true" />
                                      Sensitive
                                    </span>
                                  )}
                                  {changed && (
                                    <Tag size="extra-small" appearance="outline">
                                      {checked ? 'Added' : 'Removed'}
                                    </Tag>
                                  )}
                                </div>
                                <p className="mt-0.5 text-[11px] leading-snug text-ink-muted">
                                  {perm.description}
                                </p>
                              </div>
                            }
                          />
                        </div>
                      );
                    })}
                  </div>
                </AccordionPanel>
              </AccordionItem>
            );
          })}
        </Accordion>
      )}

      {/* Sticky Save Bar */}
      {canUpdatePermissions && (
        <div
          className={mergeClasses(
            'sticky bottom-0 z-10 space-y-3 border-t border-stroke pb-1 pt-3',
            styles.stickyFooter,
          )}
        >
          <Input
            id="role-perm-reason"
            label="Audit Reason for Permission Change (Required)"
            placeholder="e.g. Approved least-privilege Helpdesk password reset scope (Ticket #512)"
            value={reason}
            onChange={(e) => setReason(e.target.value)}
            hint="Server-side Permission-Level SoD (SOD-01..07) is enforced across this role and every assigned user."
            disabled={saving}
          />
          <div className="flex flex-wrap items-center justify-between gap-3">
            <div className="flex flex-wrap items-center gap-2 text-xs text-ink-muted tabular-nums">
              <span>
                Selected: {selectedCodes.length} permission(s) · Version v{role.version}
              </span>
              {addedCount > 0 && (
                <span className="font-medium text-status-success-fg">+{addedCount} added</span>
              )}
              {removedCount > 0 && (
                <span className="font-medium text-status-danger-fg">-{removedCount} removed</span>
              )}
            </div>
            <div className="flex items-center gap-2">
              <Button
                type="button"
                variant="secondary"
                size="small"
                icon={<ArrowReset20Regular />}
                disabled={!hasChanges || saving}
                onClick={() => setSelectedCodes(role.authorities)}
              >
                Reset
              </Button>
              <Button
                type="submit"
                size="small"
                icon={<Save20Regular />}
                disabled={!hasChanges || saving}
              >
                {saving ? 'Saving permissions...' : 'Save Permissions & Revoke Sessions'}
              </Button>
            </div>
          </div>
        </div>
      )}
    </form>
  );
}
