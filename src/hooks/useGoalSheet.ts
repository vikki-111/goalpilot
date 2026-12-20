import { useQuery, useMutation, useQueryClient } from '@tanstack/react-query';
import { endpoints, type GoalWithThrustArea } from '@/lib/endpoints';
import { isNotFound } from '@/lib/api';
import type { GoalStatus, Cycle, ThrustArea } from '@/types';

type GoalWithThrust = GoalWithThrustArea;

export function useActiveCycle() {
  return useQuery({
    queryKey: ['active-cycle'],
    queryFn: () => endpoints.cycles.active(),
  });
}

export function useThrustAreas(cycleId?: string) {
  return useQuery({
    queryKey: ['thrust-areas', cycleId],
    queryFn: () => endpoints.thrustAreas.list(cycleId),
    enabled: !!cycleId,
  });
}

export function useGoalSheet(employeeId: string, cycleId: string) {
  return useQuery({
    queryKey: ['goal-sheet', employeeId, cycleId],
    queryFn: async () => {
      const sheet = await endpoints.goalSheets
        .forEmployee(employeeId, cycleId)
        .catch((error) => {
          if (isNotFound(error)) return null;
          throw error;
        });
      if (!sheet) return null;
      const goals = await endpoints.goals.forSheet(sheet.id);
      return { sheet, goals: goals as GoalWithThrust[] };
    },
    enabled: !!employeeId && !!cycleId,
  });
}

export function useUpsertGoalSheet() {
  const queryClient = useQueryClient();

  return useMutation({
    mutationFn: async ({ employeeId, cycleId }: {
      employeeId: string;
      cycleId: string;
    }) => endpoints.goalSheets.upsert(employeeId, cycleId),
    onSuccess: (_, { employeeId, cycleId }) => {
      queryClient.invalidateQueries({ queryKey: ['goal-sheet', employeeId, cycleId] });
    },
  });
}

export function useSubmitGoalSheet() {
  const queryClient = useQueryClient();

  return useMutation({
    mutationFn: async ({ sheetId, goals }: {
      sheetId: string;
      goals: Array<{
        sheet_id: string;
        thrust_area_id: string | null;
        title: string;
        description: string | null;
        uom_type: 'min' | 'max' | 'timeline' | 'zero';
        target_value: number | null;
        target_date: string | null;
        weightage: number;
        is_shared: boolean;
        shared_parent_id: string | null;
        is_readonly_title: boolean;
        sort_order: number;
      }>;
    }) => {
      // Replace goals, then submit - both are explicit server operations.
      await endpoints.goals.replace(sheetId, goals);
      return endpoints.goalSheets.submit(sheetId);
    },
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ['goal-sheet'] });
      queryClient.invalidateQueries({ queryKey: ['approval-queue'] });
    },
  });
}

export function useUpdateGoalSheetStatus() {
  const queryClient = useQueryClient();

  return useMutation({
    mutationFn: async ({ sheetId, status, managerComment }: {
      sheetId: string;
      status: GoalStatus;
      managerComment?: string;
    }) => {
      switch (status) {
        case 'approved':
          return endpoints.goalSheets.approve(sheetId);
        case 'returned':
          return endpoints.goalSheets.returnForRework(sheetId, managerComment ?? '');
        case 'submitted':
          return endpoints.goalSheets.submit(sheetId);
        default:
          throw new Error(`Unsupported transition: ${status}`);
      }
    },
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ['goal-sheet'] });
      queryClient.invalidateQueries({ queryKey: ['approval-queue'] });
    },
  });
}

export type { Cycle, ThrustArea };
