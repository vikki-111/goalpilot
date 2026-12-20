import { useQuery } from '@tanstack/react-query';
import { endpoints } from '@/lib/endpoints';
import type { Quarter } from '@/types';

/**
 * Admin dashboard data. The server computes each aggregate in one request; the old
 * client-side fan-out across profiles/goals/achievements is gone.
 */

export function useOrgStats(cycleId: string) {
  return useQuery({
    queryKey: ['org-stats', cycleId],
    queryFn: () => endpoints.dashboard.orgStats(cycleId),
    enabled: !!cycleId,
  });
}

export function useCheckinCompletion(cycleId: string, quarter: Quarter) {
  return useQuery({
    queryKey: ['checkin-completion', cycleId, quarter],
    queryFn: () => endpoints.dashboard.checkinCompletion(cycleId, quarter),
    enabled: !!cycleId && !!quarter,
  });
}

export function useRecentAuditEvents(limit = 5) {
  return useQuery({
    queryKey: ['recent-audit-events', limit],
    queryFn: async () => {
      const rows = await endpoints.auditLog.recent();
      return rows.slice(0, limit);
    },
  });
}

export function useDepartmentSummary(cycleId: string, quarter: Quarter) {
  return useQuery({
    queryKey: ['department-summary', cycleId, quarter],
    queryFn: () => endpoints.dashboard.departments(cycleId, quarter),
    enabled: !!cycleId && !!quarter,
  });
}
