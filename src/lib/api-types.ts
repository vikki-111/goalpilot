/**
 * Wire types for the Spring Boot API (camelCase, matching the Java records in
 * backend/.../web/dto/Dtos.java). Pages never import from here: mappers.ts converts
 * these into the app's snake_case models.
 */
import type { CheckinStatus, Goal, GoalSheet, Quarter, UserRole } from '@/types';

export interface ApiProfile {
  id: string;
  fullName: string;
  email: string;
  role: UserRole;
  department: string | null;
  managerId: string | null;
  managerName: string | null;
}

export interface ApiCycle {
  id: string;
  year: number;
  label: string;
  goalSettingOpens: string;
  q1Opens: string;
  q2Opens: string;
  q3Opens: string;
  q4Opens: string;
  isActive: boolean;
}

export interface ApiThrustArea {
  id: string;
  name: string;
  cycleId: string | null;
}

export interface ApiGoal {
  id: string;
  sheetId: string;
  thrustAreaId: string | null;
  thrustAreaName: string | null;
  title: string;
  description: string | null;
  uomType: Goal['uom_type'];
  targetValue: number | null;
  targetDate: string | null;
  weightage: number;
  isShared: boolean;
  sharedParentId: string | null;
  isReadonlyTitle: boolean;
  sortOrder: number;
}

export interface ApiGoalSheet {
  id: string;
  employeeId: string;
  employeeName: string;
  department: string | null;
  cycleId: string;
  status: GoalSheet['status'];
  submittedAt: string | null;
  approvedAt: string | null;
  approvedBy: string | null;
  managerComment: string | null;
  lockedAt: string | null;
  createdAt: string | null;
}

export interface ApiAchievement {
  id: string;
  goalId: string;
  quarter: Quarter;
  cycleId: string | null;
  actualValue: number | null;
  actualDate: string | null;
  status: CheckinStatus;
  score: number | null;
  employeeNote: string | null;
  submittedAt: string | null;
}

export interface ApiComment {
  id: string;
  achievementId: string;
  managerId: string;
  managerName: string;
  comment: string;
  createdAt: string;
}

export interface ApiEscalationRule {
  id: string;
  ruleType: string;
  thresholdDays: number;
  isActive: boolean;
}

export interface ApiEscalationLog {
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

export interface ApiAuditLog {
  id: string;
  actorId: string | null;
  actorName: string | null;
  entityType: string;
  entityId: string;
  action: string;
  beforeState: unknown;
  afterState: unknown;
  createdAt: string;
}

export interface ApiAchievementView {
  id: string;
  goalId: string;
  quarter: string;
  status: CheckinStatus;
  score: number | null;
  actualValue: number | null;
  actualDate: string | null;
}

export interface ApiCheckinGoal {
  id: string;
  title: string;
  uomType: Goal['uom_type'];
  targetValue: string | null;
  targetDate: string | null;
  weightage: number;
  achievement: ApiAchievementView | null;
}

export interface ApiCheckinDetail {
  employeeId: string;
  employeeName: string;
  department: string | null;
  sheetId: string;
  sheetStatus: GoalSheet['status'];
  goals: ApiCheckinGoal[];
}

export interface ApiOrgStats {
  totalEmployees: number;
  goalsSubmitted: number;
  goalsApproved: number;
  goalsPending: number;
}

export interface ApiCheckinCompletion {
  quarter: string;
  submittedCount: number;
  totalEmployees: number;
  completionPct: number;
}

export interface ApiTeamSheet {
  id: string;
  employeeId: string;
  employeeName: string;
  department: string | null;
  email: string;
  cycleId: string;
  status: GoalSheet['status'];
  submittedAt: string | null;
  approvedAt: string | null;
  managerComment: string | null;
  lockedAt: string | null;
  goalCount: number;
  totalWeightage: number;
}

export interface ApiTeamSummary {
  employeeId: string;
  fullName: string;
  department: string | null;
  quarter: Quarter;
  achievementsSubmitted: number;
  totalGoals: number;
  avgScore: number | null;
}

export interface ApiDepartmentSummary {
  department: string;
  employeeCount: number;
  avgScore: number | null;
  checkinPct: number;
}

/** Flat report row (one goal/quarter) returned by /api/reports/checkin-rows. */
export interface ReportRow {
  employee: string;
  department: string;
  manager: string;
  goalTitle: string;
  thrustArea: string;
  uomType: string;
  target: string;
  quarter: string;
  actual: string;
  score: number | null;
  status: string;
}

/** Pivoted report row (one goal) returned by /api/reports/rows. */
export interface GoalReportRow {
  employee: string;
  department: string;
  goalTitle: string;
  thrustArea: string;
  uomType: string;
  target: string;
  q1Actual: string;
  q2Actual: string;
  q3Actual: string;
  q4Actual: string;
  q1Score: number | null;
  q2Score: number | null;
  q3Score: number | null;
  q4Score: number | null;
}
