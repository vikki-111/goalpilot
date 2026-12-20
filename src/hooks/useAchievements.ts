import { useQuery, useMutation, useQueryClient } from '@tanstack/react-query';
import { endpoints } from '@/lib/endpoints';
import type { Achievement, Quarter } from '@/types';

/**
 * Achievements are addressed by (employee, quarter, cycle) on the server; the previous
 * per-goal client queries are gone.
 */

export function useUpsertAchievement() {
  const queryClient = useQueryClient();

  return useMutation({
    mutationFn: async ({
      goalId,
      quarter,
      cycleId,
      actualValue,
      actualDate,
      status,
      employeeNote,
      score,
    }: {
      goalId: string;
      quarter: Quarter;
      cycleId: string;
      actualValue: number | null;
      actualDate: string | null;
      status: Achievement['status'];
      employeeNote: string | null;
      score: number | null;
    }) => endpoints.achievements.upsert(goalId, quarter, cycleId, {
      actualValue,
      actualDate,
      status,
      employeeNote,
      score,
    }),
    onSuccess: (_, { goalId, quarter, cycleId }) => {
      queryClient.invalidateQueries({ queryKey: ['achievements', goalId, quarter, cycleId] });
      queryClient.invalidateQueries({ queryKey: ['employee-achievements'] });
    },
  });
}

export function useCheckinComments(achievementId: string) {
  return useQuery({
    queryKey: ['checkin-comments', achievementId],
    queryFn: () => endpoints.achievements.comments(achievementId),
    enabled: !!achievementId,
  });
}

export function useAddCheckinComment() {
  const queryClient = useQueryClient();

  return useMutation({
    mutationFn: async ({ achievementId, comment }: {
      achievementId: string;
      comment: string;
      managerId?: string;
    }) => endpoints.achievements.addComment(achievementId, comment),
    onSuccess: (_, { achievementId }) => {
      queryClient.invalidateQueries({ queryKey: ['checkin-comments', achievementId] });
    },
  });
}

/** All achievements for an employee in a cycle, across quarters. */
export function useEmployeeAchievements(employeeId: string, cycleId: string) {
  return useQuery({
    queryKey: ['employee-achievements', employeeId, cycleId],
    queryFn: async () => {
      const quarters: Quarter[] = ['Q1', 'Q2', 'Q3', 'Q4'];
      const batches = await Promise.all(
        quarters.map((quarter) => endpoints.achievements.forEmployee(employeeId, quarter, cycleId)),
      );
      return batches.flat() as Achievement[];
    },
    enabled: !!employeeId && !!cycleId,
  });
}

