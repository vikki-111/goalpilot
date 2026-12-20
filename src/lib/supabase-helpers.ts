import type { Goal, GoalSheet, GoalStatus } from '@/types';
import { endpoints } from '@/lib/endpoints';

/**
 * Sheet/goal helpers over the API. Status transitions are explicit operations on the
 * server (submit/approve/return), so callers pass the transition they mean rather than
 * writing a status field directly.
 */

export async function upsertGoalSheet(data: {
  employee_id: string;
  cycle_id: string;
  status?: GoalStatus;
}): Promise<GoalSheet> {
  return endpoints.goalSheets.upsert(data.employee_id, data.cycle_id, data.status);
}

export async function submitGoalSheet(sheetId: string): Promise<GoalSheet> {
  return endpoints.goalSheets.submit(sheetId);
}

export async function approveGoalSheet(sheetId: string): Promise<GoalSheet> {
  return endpoints.goalSheets.approve(sheetId);
}

export async function returnGoalSheet(sheetId: string, comment: string): Promise<GoalSheet> {
  return endpoints.goalSheets.returnForRework(sheetId, comment);
}

/**
 * Appends a single goal to a sheet. The API creates one goal; it does not replace the
 * sheet's other goals (the submit flow uses replace explicitly).
 */
export async function insertGoal(data: Omit<Goal, 'id' | 'created_at'>): Promise<Goal> {
  return endpoints.goals.create(data);
}

/**
 * Appends goals to their sheets. This is the correct semantic for shared-goal pushes:
 * each employee keeps their own goals and gains the shared one.
 */
export async function insertGoals(data: Array<Omit<Goal, 'id' | 'created_at'>>): Promise<void> {
  for (const goal of data) {
    await endpoints.goals.create(goal);
  }
}

export async function updateGoal(id: string, data: Partial<Goal>): Promise<void> {
  await endpoints.goals.update(id, data);
}

export async function deleteGoal(id: string): Promise<void> {
  await endpoints.goals.remove(id);
}

export async function fetchGoalsBySheet(sheetId: string): Promise<Goal[]> {
  return endpoints.goals.forSheet(sheetId);
}

export async function fetchGoalSheetByEmployee(employeeId: string, cycleId: string): Promise<GoalSheet | null> {
  try {
    return await endpoints.goalSheets.forEmployee(employeeId, cycleId);
  } catch (error) {
    if (error instanceof Error && /not found/i.test(error.message)) return null;
    throw error;
  }
}
