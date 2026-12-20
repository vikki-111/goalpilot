import { useQuery } from '@tanstack/react-query';
import { endpoints } from '@/lib/endpoints';
import type { Quarter } from '@/types';

/**
 * Team dashboard data. Each widget is one server aggregate instead of a chain of
 * client-side Supabase queries.
 */

export function useTeamSheets(_managerId: string, cycleId: string) {
  return useQuery({
    queryKey: ['team-sheets', cycleId],
    queryFn: () => endpoints.dashboard.teamSheets(cycleId),
    enabled: !!cycleId,
  });
}

export function useTeamAchievementSummary(_managerId: string, cycleId: string, quarter: Quarter) {
  return useQuery({
    queryKey: ['team-summary', cycleId, quarter],
    queryFn: () => endpoints.dashboard.teamSummary(cycleId, quarter),
    enabled: !!cycleId && !!quarter,
  });
}
