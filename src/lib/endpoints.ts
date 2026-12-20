import { api } from '@/lib/api';
import type { GoalSheet, Quarter } from '@/types';
import type {
  ApiAchievement,
  ApiAuditLog,
  ApiCheckinCompletion,
  ApiCheckinDetail,
  ApiComment,
  ApiCycle,
  ApiDepartmentSummary,
  ApiEscalationRule,
  ApiGoal,
  ApiGoalSheet,
  ApiOrgStats,
  ApiProfile,
  ApiTeamSheet,
  ApiTeamSummary,
  ApiThrustArea,
  GoalReportRow,
  ReportRow,
} from '@/lib/api-types';
import {
  toAchievement,
  toApiGoalRow,
  toComment,
  toCycle,
  toGoal,
  toGoalSheet,
  toProfile,
  toThrustArea,
} from '@/lib/mappers';

export type { GoalWithThrustArea, GoalSheetWithEmployee } from '@/lib/mappers';
export { isNotFound } from '@/lib/api';

export interface EscalationRule {
  id: string;
  ruleType: string;
  thresholdDays: number;
  isActive: boolean;
}

export interface EscalationLogEntry {
  id: string;
  ruleType: string;
  employeeId: string;
  employeeName: string;
  managerId: string | null;
  managerName: string | null;
  cycleId: string;
  quarter: Quarter | null;
  escalationLevel: number;
  resolved: boolean;
  createdAt: string;
}

export interface QoQPoint {
  quarter: string;
  scores: Record<string, number>;
}

export interface HeatmapRow {
  employee: string;
  department: string;
  q1: number | null;
  q2: number | null;
  q3: number | null;
  q4: number | null;
}

export interface NamedCount {
  name: string;
  value: number;
}

export interface Distribution {
  byThrust: NamedCount[];
  byUom: NamedCount[];
}

export interface ManagerEffectiveness {
  name: string;
  percentage: number;
  completed: number;
  total: number;
}

function query(params: Record<string, string | undefined>): string {
  const entries = Object.entries(params).filter(([, v]) => v !== undefined) as [string, string][];
  return entries.length ? `?${new URLSearchParams(entries).toString()}` : '';
}

// ---------------------------------------------------------------- endpoints

export const endpoints = {
  auth: {
    login: async (email: string, password: string) => {
      const result = await api.post<{ token: string; user: { id: string; email: string }; profile: ApiProfile }>(
        '/api/auth/login',
        { email, password },
      );
      return { token: result.token, profile: toProfile(result.profile) };
    },
    me: async () => toProfile(await api.get<ApiProfile>('/api/auth/me')),
  },

  profiles: {
    list: async () => (await api.get<ApiProfile[]>('/api/profiles')).map(toProfile),
    employees: async () => (await api.get<ApiProfile[]>('/api/profiles/employees')).map(toProfile),
    reports: async () => (await api.get<ApiProfile[]>('/api/profiles/reports')).map(toProfile),
    managers: async () => (await api.get<ApiProfile[]>('/api/profiles/managers')).map(toProfile),
    update: async (id: string, patch: Record<string, unknown>) =>
      toProfile(await api.patch<ApiProfile>(`/api/profiles/${id}`, {
        fullName: patch.fullName ?? patch.full_name,
        department: patch.department,
        role: patch.role,
        managerId: patch.managerId ?? patch.manager_id,
      })),
    assignDepartment: async (department: string | null) =>
      api.post<void>('/api/profiles/departments/assign', { department }),
    removeDepartment: async (department: string) =>
      api.post<void>('/api/profiles/departments/remove', { department }),
  },

  cycles: {
    active: async () => toCycle(await api.get<ApiCycle>('/api/cycles/active')),
    list: async () => (await api.get<ApiCycle[]>('/api/cycles')).map(toCycle),
    activate: async (id: string) => toCycle(await api.post<ApiCycle>(`/api/cycles/${id}/activate`)),
    create: async (body: Record<string, unknown>) => toCycle(await api.post<ApiCycle>('/api/cycles', body)),
    update: async (id: string, body: Record<string, unknown>) =>
      toCycle(await api.patch<ApiCycle>(`/api/cycles/${id}`, body)),
    remove: (id: string) => api.delete<void>(`/api/cycles/${id}`),
  },

  thrustAreas: {
    list: async (cycleId?: string) =>
      (await api.get<ApiThrustArea[]>(`/api/thrust-areas${query({ cycleId })}`)).map(toThrustArea),
  },

  goalSheets: {
    forEmployee: async (employeeId: string, cycleId: string) =>
      toGoalSheet(await api.get<ApiGoalSheet>(`/api/goal-sheets/employee/${employeeId}/cycle/${cycleId}`)),
    byId: async (sheetId: string) =>
      toGoalSheet(await api.get<ApiGoalSheet>(`/api/goal-sheets/${sheetId}`)),
    approvalQueue: async () =>
      (await api.get<ApiGoalSheet[]>('/api/goal-sheets/approval-queue')).map(toGoalSheet),
    forCycle: async (cycleId: string) =>
      (await api.get<ApiGoalSheet[]>(`/api/goal-sheets/cycle/${cycleId}`)).map(toGoalSheet),
    upsert: async (employeeId: string, cycleId: string) =>
      toGoalSheet(await api.post<ApiGoalSheet>('/api/goal-sheets', { employeeId, cycleId })),
    submit: async (id: string) => toGoalSheet(await api.post<ApiGoalSheet>(`/api/goal-sheets/${id}/submit`)),
    approve: async (id: string) => toGoalSheet(await api.post<ApiGoalSheet>(`/api/goal-sheets/${id}/approve`)),
    returnForRework: async (id: string, comment: string) =>
      toGoalSheet(await api.post<ApiGoalSheet>(`/api/goal-sheets/${id}/return`, { comment })),
    unlock: async (id: string) => toGoalSheet(await api.post<ApiGoalSheet>(`/api/goal-sheets/${id}/unlock`)),
  },

  goals: {
    forSheet: async (sheetId: string) =>
      (await api.get<ApiGoal[]>(`/api/goals/sheet/${sheetId}`)).map(toGoal),
    create: async (row: Record<string, unknown>) =>
      toGoal(await api.post<ApiGoal>('/api/goals', toApiGoalRow(row))),
    bulkCreate: async (rows: Array<Record<string, unknown>>) =>
      (await api.post<ApiGoal[]>('/api/goals/bulk', rows.map(toApiGoalRow))).map(toGoal),
    replace: async (sheetId: string, rows: Array<Record<string, unknown>>) =>
      (await api.put<ApiGoal[]>(`/api/goals/sheet/${sheetId}`, rows.map(toApiGoalRow))).map(toGoal),
    update: async (id: string, patch: Record<string, unknown>) =>
      toGoal(await api.patch<ApiGoal>(`/api/goals/${id}`, {
        title: patch.title,
        description: patch.description,
        weightage: patch.weightage,
        sortOrder: patch.sort_order ?? patch.sortOrder,
      })),
    remove: (id: string) => api.delete<void>(`/api/goals/${id}`),
  },

  achievements: {
    forEmployee: async (employeeId: string, quarter: Quarter, cycleId: string) =>
      (await api.get<ApiAchievement[]>(
        `/api/achievements${query({ employeeId, quarter, cycleId })}`,
      )).map(toAchievement),
    upsert: async (goalId: string, quarter: Quarter, cycleId: string, body: Record<string, unknown>) =>
      toAchievement(await api.put<ApiAchievement>(
        `/api/achievements/goal/${goalId}${query({ quarter, cycleId })}`,
        {
          actualValue: body.actualValue ?? body.actual_value,
          actualDate: body.actualDate ?? body.actual_date,
          status: body.status,
          score: body.score,
          employeeNote: body.employeeNote ?? body.employee_note,
        },
      )),
    comments: async (achievementId: string) =>
      (await api.get<ApiComment[]>(`/api/achievements/${achievementId}/comments`)).map(toComment),
    addComment: async (achievementId: string, comment: string) =>
      toComment(await api.post<ApiComment>(`/api/achievements/${achievementId}/comments`, { comment })),
  },

  escalation: {
    rules: async () =>
      (await api.get<ApiEscalationRule[]>('/api/escalation/rules')).map((r) => ({
        id: r.id,
        rule_type: r.ruleType,
        threshold_days: r.thresholdDays,
        is_active: r.isActive,
      })),
    updateRule: async (id: string, patch: { thresholdDays?: number; isActive?: boolean }) => {
      const r = await api.patch<ApiEscalationRule>(`/api/escalation/rules/${id}`, patch);
      return { id: r.id, rule_type: r.ruleType, threshold_days: r.thresholdDays, is_active: r.isActive };
    },
    log: async () =>
      (await api.get<EscalationLogEntry[]>('/api/escalation/log')).map((l) => ({
        id: l.id,
        rule_type: l.ruleType,
        employee_id: l.employeeId,
        employee_name: l.employeeName,
        manager_id: l.managerId,
        manager_name: l.managerName,
        cycle_id: l.cycleId,
        quarter: l.quarter,
        escalation_level: l.escalationLevel,
        resolved: l.resolved,
        created_at: l.createdAt,
      })),
    resolve: (id: string) => api.post<void>(`/api/escalation/log/${id}/resolve`),
    scan: () => api.post<{ created: number; updated: number }>('/api/escalation/scan'),
  },

  auditLog: {
    recent: async () =>
      (await api.get<ApiAuditLog[]>('/api/audit-log')).map((l) => ({
        id: l.id,
        actor_id: l.actorId,
        actor_name: l.actorName,
        entity_type: l.entityType,
        entity_id: l.entityId,
        action: l.action,
        before_state: l.beforeState as Record<string, unknown> | null,
        after_state: l.afterState as Record<string, unknown> | null,
        created_at: l.createdAt,
      })),
  },

  analytics: {
    qoq: () => api.get<QoQPoint[]>('/api/analytics/qoq'),
    heatmap: () => api.get<HeatmapRow[]>('/api/analytics/heatmap'),
    distribution: () => api.get<Distribution>('/api/analytics/distribution'),
    managerEffectiveness: () => api.get<ManagerEffectiveness[]>('/api/analytics/manager-effectiveness'),
  },

  dashboard: {
    // The dashboard views were written against snake_case models, like the rest of the
    // app; normalise here so no page has to know about the API's camelCase wire format.
    orgStats: async (cycleId: string) => {
      const s = await api.get<ApiOrgStats>(`/api/dashboard/org-stats${query({ cycleId })}`);
      return {
        total_employees: s.totalEmployees,
        goals_submitted: s.goalsSubmitted,
        goals_approved: s.goalsApproved,
        goals_pending: s.goalsPending,
      };
    },
    checkinCompletion: async (cycleId: string, quarter: Quarter) => {
      const c = await api.get<ApiCheckinCompletion>(
        `/api/dashboard/checkin-completion${query({ cycleId, quarter })}`,
      );
      return {
        quarter: c.quarter,
        submitted_count: c.submittedCount,
        total_employees: c.totalEmployees,
        completion_pct: c.completionPct,
      };
    },
    teamSheets: async (cycleId: string) =>
      (await api.get<ApiTeamSheet[]>(`/api/dashboard/team-sheets${query({ cycleId })}`)).map((s) => ({
        id: s.id,
        employee_id: s.employeeId,
        employee_name: s.employeeName,
        department: s.department,
        email: s.email,
        cycle_id: s.cycleId,
        status: s.status,
        submitted_at: s.submittedAt,
        approved_at: s.approvedAt,
        manager_comment: s.managerComment,
        locked_at: s.lockedAt,
        goal_count: s.goalCount,
        total_weightage: s.totalWeightage,
      })),
    teamSummary: async (cycleId: string, quarter: Quarter) =>
      (await api.get<ApiTeamSummary[]>(
        `/api/dashboard/team-summary${query({ cycleId, quarter })}`,
      )).map((s) => ({
        employee_id: s.employeeId,
        full_name: s.fullName,
        department: s.department,
        quarter: s.quarter,
        achievements_submitted: s.achievementsSubmitted,
        total_goals: s.totalGoals,
        avg_score: s.avgScore,
      })),
    departments: async (cycleId: string, quarter: Quarter) =>
      (await api.get<ApiDepartmentSummary[]>(
        `/api/dashboard/departments${query({ cycleId, quarter })}`,
      )).map((d) => ({
        department: d.department,
        employee_count: d.employeeCount,
        avg_score: d.avgScore,
        checkin_pct: d.checkinPct,
      })),
    checkinDetail: async (employeeId: string, cycleId: string, quarter: Quarter) => {
      const d = await api.get<ApiCheckinDetail>(
        `/api/dashboard/checkin-detail${query({ employeeId, cycleId, quarter })}`,
      );
      return {
        employee_id: d.employeeId,
        employee_name: d.employeeName,
        department: d.department,
        sheet_id: d.sheetId,
        sheet_status: d.sheetStatus,
        goals: d.goals.map((g) => ({
          id: g.id,
          title: g.title,
          uom_type: g.uomType,
          target_value: g.targetValue,
          target_date: g.targetDate,
          weightage: g.weightage,
          achievement: g.achievement && {
            id: g.achievement.id,
            goal_id: g.achievement.goalId,
            quarter: g.achievement.quarter,
            status: g.achievement.status,
            score: g.achievement.score,
            actual_value: g.achievement.actualValue,
            actual_date: g.achievement.actualDate,
          },
        })),
      };
    },
  },
  reports: {
    /** Already pivoted server-side (ReportService.GoalReportRow). */
    goalRows: (cycleId: string) =>
      api.get<GoalReportRow[]>(`/api/reports/rows${query({ cycleId })}`),
    /** Flat check-in rows (one per goal/quarter). */
    checkinRows: async (cycleId: string) =>
      (await api.get<ReportRow[]>(`/api/reports/checkin-rows${query({ cycleId })}`)).map((r) => ({
        employee: r.employee,
        manager: r.manager,
        department: r.department,
        quarter: r.quarter as Quarter,
        goal: r.goalTitle,
        uom: r.uomType,
        target: r.target,
        actual: r.actual,
        score: r.score,
        status: r.status,
      })),
    departments: () => api.get<string[]>('/api/reports/departments'),
  },
};

// ---- wire shapes from the dashboard endpoints

export type { GoalReportRow } from '@/lib/api-types';



// ---- normalised shapes the React views consume

export interface OrgStats {
  total_employees: number;
  goals_submitted: number;
  goals_approved: number;
  goals_pending: number;
}

export interface CheckinCompletion {
  quarter: string;
  submitted_count: number;
  total_employees: number;
  completion_pct: number;
}

export interface TeamSheet {
  id: string;
  employee_id: string;
  employee_name: string;
  department: string | null;
  email: string;
  cycle_id: string;
  status: GoalSheet['status'];
  submitted_at: string | null;
  approved_at: string | null;
  manager_comment: string | null;
  locked_at: string | null;
  goal_count: number;
  total_weightage: number;
}

export interface TeamSummary {
  employee_id: string;
  full_name: string;
  department: string | null;
  quarter: Quarter;
  achievements_submitted: number;
  total_goals: number;
  avg_score: number | null;
}

export interface DepartmentSummary {
  department: string;
  employee_count: number;
  avg_score: number | null;
  checkin_pct: number;
}
