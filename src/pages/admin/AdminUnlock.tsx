import { useQuery, useMutation, useQueryClient } from '@tanstack/react-query';
import { endpoints } from '@/lib/endpoints';
import { useActiveCycle } from '@/hooks/useGoalSheet';
import { Card, CardContent, CardHeader, CardTitle } from '@/components/ui/card';
import { Badge } from '@/components/ui/badge';
import { Button } from '@/components/ui/button';
import { Skeleton } from '@/components/ui/skeleton';
import { Table, TableBody, TableCell, TableHead, TableHeader, TableRow } from '@/components/ui/table';
import { useToast } from '@/hooks/use-toast';
import { Lock, Unlock, AlertTriangle } from 'lucide-react';
import type { GoalSheet } from '@/types';

interface SheetWithDetails extends GoalSheet {
  employee_name: string;
  department: string;
  goal_count: number;
}

export function AdminUnlock() {
  const { toast } = useToast();
  const queryClient = useQueryClient();
  const { data: cycle } = useActiveCycle();

  const { data: sheets, isLoading } = useQuery({
    queryKey: ['admin-locked-sheets', cycle?.id],
    queryFn: async () => {
      // teamSheets already carries the real goal count and total weightage.
      const sheets = await endpoints.dashboard.teamSheets(cycle!.id);
      return sheets
        .filter((sheet) => sheet.status === 'approved')
        .map((sheet) => ({
          id: sheet.id,
          employee_id: sheet.employee_id,
          cycle_id: sheet.cycle_id,
          status: sheet.status,
          submitted_at: sheet.submitted_at,
          approved_at: sheet.approved_at,
          approved_by: null,
          manager_comment: sheet.manager_comment,
          locked_at: sheet.locked_at ?? null,
          created_at: sheet.submitted_at ?? '',
          employee_name: sheet.employee_name,
          department: sheet.department ?? '—',
          goal_count: sheet.goal_count,
        })) as SheetWithDetails[];
    },
    enabled: !!cycle,
  });

  const unlockSheet = useMutation({
    mutationFn: (sheetId: string) => endpoints.goalSheets.unlock(sheetId),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ['admin-locked-sheets'] });
      toast({ title: 'Goals unlocked', description: 'Employee can now edit their goals.', variant: 'success' });
    },
  });

  if (isLoading) {
    return (
      <div className="space-y-6">
        <Skeleton className="h-8 w-48" />
        <Skeleton className="h-48 w-full" />
      </div>
    );
  }

  return (
    <div className="space-y-6">
      <div>
        <h1 className="text-3xl font-bold tracking-tight">Unlock Goals</h1>
        <p className="text-muted-foreground mt-1">Revert approved goal sheets to editable state</p>
      </div>

      <Card className="border-amber-300 bg-amber-50">
        <CardContent className="pt-4">
          <div className="flex items-start gap-3">
            <AlertTriangle className="h-5 w-5 text-amber-600 mt-0.5 shrink-0" />
            <div>
              <p className="text-sm font-medium text-amber-800">Caution</p>
              <p className="text-sm text-amber-700 mt-1">
                Unlocking a goal sheet reverts it to &quot;approved&quot; status, allowing the employee to edit their goals.
                This action is logged in the audit trail.
              </p>
            </div>
          </div>
        </CardContent>
      </Card>

      <Card>
        <CardHeader className="pb-3">
          <CardTitle className="text-base">Approved &amp; Locked Goal Sheets</CardTitle>
        </CardHeader>
        <CardContent>
          {sheets?.length === 0 ? (
            <p className="text-muted-foreground text-center py-8">No approved or locked goal sheets.</p>
          ) : (
            <Table>
              <TableHeader>
                <TableRow>
                  <TableHead>Employee</TableHead>
                  <TableHead>Department</TableHead>
                  <TableHead>Goals</TableHead>
                  <TableHead>Status</TableHead>
                  <TableHead>Approved At</TableHead>
                  <TableHead>Locked At</TableHead>
                  <TableHead></TableHead>
                </TableRow>
              </TableHeader>
              <TableBody>
                {sheets?.map((sheet) => (
                  <TableRow key={sheet.id}>
                    <TableCell className="font-medium">{sheet.employee_name}</TableCell>
                    <TableCell>{sheet.department}</TableCell>
                    <TableCell>{sheet.goal_count}</TableCell>
                    <TableCell>
                      <Badge variant={sheet.locked_at ? 'success' : 'info'} className="text-xs capitalize">
                        {sheet.locked_at ? <Lock className="mr-1 h-3 w-3" /> : null}
                        {sheet.locked_at ? 'locked' : sheet.status}
                      </Badge>
                    </TableCell>
                    <TableCell className="text-xs whitespace-nowrap">
                      {sheet.approved_at ? new Date(sheet.approved_at).toLocaleDateString() : '—'}
                    </TableCell>
                    <TableCell className="text-xs whitespace-nowrap">
                      {sheet.locked_at ? new Date(sheet.locked_at).toLocaleDateString() : '—'}
                    </TableCell>
                    <TableCell>
                      <Button
                        variant="outline"
                        size="sm"
                        onClick={() => {
                          if (confirm(`Unlock goals for ${sheet.employee_name}? They will be able to edit their goal sheet.`)) {
                            unlockSheet.mutate(sheet.id);
                          }
                        }}
                        disabled={unlockSheet.isPending}
                      >
                        <Unlock className="mr-1 h-3 w-3" />
                        Unlock
                      </Button>
                    </TableCell>
                  </TableRow>
                ))}
              </TableBody>
            </Table>
          )}
        </CardContent>
      </Card>
    </div>
  );
}
