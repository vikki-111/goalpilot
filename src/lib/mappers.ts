/**
 * Mapping between the API's camelCase wire types and the app's snake_case models.
 *
 * This is the only module that knows both shapes. Pages and hooks use the models in
 * types/index.ts; endpoints.ts calls these mappers and never leaks wire types upward.
 */
import type {
  Achievement,
  CheckinComment,
  Cycle,
  Goal,
  GoalSheet,
  Profile,
  ThrustArea,
} from '@/types';
import type {
  ApiAchievement,
  ApiComment,
  ApiCycle,
  ApiGoal,
  ApiGoalSheet,
  ApiProfile,
  ApiThrustArea,
} from '@/lib/api-types';

export const toProfile = (p: ApiProfile): Profile => ({
  id: p.id,
  full_name: p.fullName,
  email: p.email,
  role: p.role,
  department: p.department,
  manager_id: p.managerId,
});

export const toCycle = (c: ApiCycle): Cycle => ({
  id: c.id,
  year: c.year,
  label: c.label,
  goal_setting_opens: c.goalSettingOpens,
  q1_opens: c.q1Opens,
  q2_opens: c.q2Opens,
  q3_opens: c.q3Opens,
  q4_opens: c.q4Opens,
  is_active: c.isActive,
});

export const toThrustArea = (t: ApiThrustArea): ThrustArea => ({
  id: t.id,
  name: t.name,
  cycle_id: t.cycleId,
});

/** Goals carry the joined thrust-area name that the UI renders. */
export type GoalWithThrustArea = Goal & { thrust_areas: { name: string } | null };

export const toGoal = (g: ApiGoal): GoalWithThrustArea => ({
  id: g.id,
  sheet_id: g.sheetId,
  thrust_area_id: g.thrustAreaId,
  title: g.title,
  description: g.description,
  uom_type: g.uomType,
  target_value: g.targetValue,
  target_date: g.targetDate,
  weightage: g.weightage,
  is_shared: g.isShared,
  shared_parent_id: g.sharedParentId,
  is_readonly_title: g.isReadonlyTitle,
  sort_order: g.sortOrder,
  thrust_areas: g.thrustAreaName ? { name: g.thrustAreaName } : null,
});

/** Sheets carry the joined employee name/department the UI renders. */
export type GoalSheetWithEmployee = GoalSheet & {
  employee_name: string;
  department: string | null;
};

export const toGoalSheet = (s: ApiGoalSheet): GoalSheetWithEmployee => ({
  id: s.id,
  employee_id: s.employeeId,
  cycle_id: s.cycleId,
  status: s.status,
  submitted_at: s.submittedAt,
  approved_at: s.approvedAt,
  approved_by: s.approvedBy,
  manager_comment: s.managerComment,
  locked_at: s.lockedAt,
  created_at: s.createdAt ?? undefined,
  employee_name: s.employeeName,
  department: s.department,
});

export const toAchievement = (a: ApiAchievement): Achievement => ({
  id: a.id,
  goal_id: a.goalId,
  quarter: a.quarter,
  cycle_id: a.cycleId,
  actual_value: a.actualValue,
  actual_date: a.actualDate,
  status: a.status,
  score: a.score,
  employee_note: a.employeeNote,
  submitted_at: a.submittedAt,
});

export const toComment = (c: ApiComment): CheckinComment & { manager_name: string } => ({
  id: c.id,
  achievement_id: c.achievementId,
  manager_id: c.managerId,
  comment: c.comment,
  created_at: c.createdAt,
  manager_name: c.managerName,
});

/** Outgoing: the app's snake_case goal model -> the API's camelCase request. */
export function toApiGoalRow(row: Record<string, unknown>): Record<string, unknown> {
  return {
    sheetId: row.sheet_id,
    thrustAreaId: row.thrust_area_id,
    title: row.title,
    description: row.description,
    uomType: row.uom_type,
    targetValue: row.target_value,
    targetDate: row.target_date,
    weightage: row.weightage,
    shared: row.is_shared ?? false,
    readonlyTitle: row.is_readonly_title ?? false,
    sortOrder: row.sort_order ?? 0,
  };
}
