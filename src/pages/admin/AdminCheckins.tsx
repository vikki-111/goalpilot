import { useState, useMemo } from 'react';
import { useQuery } from '@tanstack/react-query';
import { endpoints } from '@/lib/endpoints';
import { useActiveCycle } from '@/hooks/useGoalSheet';
import { Card, CardContent, CardHeader, CardTitle } from '@/components/ui/card';
import { Select, SelectContent, SelectItem, SelectTrigger, SelectValue } from '@/components/ui/select';
import { Table, TableBody, TableCell, TableHead, TableHeader, TableRow } from '@/components/ui/table';
import { Badge } from '@/components/ui/badge';
import { Skeleton } from '@/components/ui/skeleton';
import { ScoreBadge } from '@/components/checkins/ScoreBadge';
import { getQuarterLabel } from '@/lib/cycle';
import { Users } from 'lucide-react';
import type { Quarter } from '@/types';

const QUARTERS: Quarter[] = ['Q1', 'Q2', 'Q3', 'Q4'];

interface CheckinRow {
  employee: string;
  manager: string;
  department: string;
  quarter: Quarter;
  goal: string;
  uom: string;
  target: string;
  actual: string;
  score: number | null;
  status: string;
}

export function AdminCheckins() {
  const { data: cycle } = useActiveCycle();
  const [filterDepartment, setFilterDepartment] = useState<string>('all');
  const [filterManager, setFilterManager] = useState<string>('all');
  const [filterQuarter, setFilterQuarter] = useState<string>('all');

  const { data: rows, isLoading } = useQuery({
    queryKey: ['admin-checkins', cycle?.id, filterDepartment, filterManager, filterQuarter],
    queryFn: async () => {
      const rows = await endpoints.reports.checkinRows(cycle!.id);
      return rows as unknown as CheckinRow[];
    },
    enabled: !!cycle,
  });

  const { data: departments } = useQuery({
    queryKey: ['admin-checkin-departments'],
    queryFn: () => endpoints.reports.departments(),
  });

  const { data: managers } = useQuery({
    queryKey: ['admin-checkin-managers'],
    queryFn: async () => (await endpoints.profiles.managers()).map((m) => m.full_name),
  });

  const filteredRows = useMemo(() => {
    return (rows ?? []).filter((row) => {
      if (filterDepartment !== 'all' && row.department !== filterDepartment) return false;
      if (filterManager !== 'all' && row.manager !== filterManager) return false;
      if (filterQuarter !== 'all' && row.quarter !== filterQuarter) return false;
      return true;
    });
  }, [rows, filterDepartment, filterManager, filterQuarter]);

  const statusLabels: Record<string, string> = {
    not_started: 'Not Started',
    on_track: 'On Track',
    completed: 'Completed',
  };

  if (isLoading) {
    return (
      <div className="space-y-6">
        <Skeleton className="h-8 w-48" />
        <Skeleton className="h-64 w-full" />
      </div>
    );
  }

  return (
    <div className="space-y-6">
      <div>
        <h1 className="text-3xl font-bold tracking-tight">Org Check-ins</h1>
        <p className="text-muted-foreground mt-1">Read-only view of all team check-ins across the organization</p>
      </div>

      <Card>
        <CardHeader className="pb-3">
          <CardTitle className="text-base">Filters</CardTitle>
        </CardHeader>
        <CardContent>
          <div className="flex flex-wrap gap-4">
            <div className="space-y-1">
              <label className="text-sm font-medium">Department</label>
              <Select value={filterDepartment} onValueChange={setFilterDepartment}>
                <SelectTrigger className="w-48">
                  <SelectValue placeholder="All departments" />
                </SelectTrigger>
                <SelectContent>
                  <SelectItem value="all">All departments</SelectItem>
                  {departments?.map((dept) => (
                    <SelectItem key={dept} value={dept}>{dept}</SelectItem>
                  ))}
                </SelectContent>
              </Select>
            </div>

            <div className="space-y-1">
              <label className="text-sm font-medium">Manager</label>
              <Select value={filterManager} onValueChange={setFilterManager}>
                <SelectTrigger className="w-48">
                  <SelectValue placeholder="All managers" />
                </SelectTrigger>
                <SelectContent>
                  <SelectItem value="all">All managers</SelectItem>
                  {managers?.map((mgr) => (
                    <SelectItem key={mgr} value={mgr}>{mgr}</SelectItem>
                  ))}
                </SelectContent>
              </Select>
            </div>

            <div className="space-y-1">
              <label className="text-sm font-medium">Quarter</label>
              <Select value={filterQuarter} onValueChange={setFilterQuarter}>
                <SelectTrigger className="w-48">
                  <SelectValue placeholder="All quarters" />
                </SelectTrigger>
                <SelectContent>
                  <SelectItem value="all">All quarters</SelectItem>
                  {QUARTERS.map((q) => (
                    <SelectItem key={q} value={q}>{getQuarterLabel(q)}</SelectItem>
                  ))}
                </SelectContent>
              </Select>
            </div>
          </div>
        </CardContent>
      </Card>

      <Card>
        <CardHeader className="pb-3">
          <CardTitle className="text-base">All Check-ins</CardTitle>
          <p className="text-xs text-muted-foreground">{filteredRows.length} entries</p>
        </CardHeader>
        <CardContent>
          {filteredRows.length === 0 ? (
            <div className="flex flex-col items-center justify-center py-12 text-center">
              <Users className="h-12 w-12 text-muted-foreground/50 mb-4" />
              <h3 className="text-lg font-medium">No check-ins found</h3>
              <p className="text-muted-foreground text-sm mt-1">
                Adjust filters or wait for employees to submit achievements.
              </p>
            </div>
          ) : (
            <div className="w-full overflow-x-auto">
              <Table>
                <TableHeader>
                  <TableRow>
                    <TableHead className="whitespace-nowrap">Employee</TableHead>
                    <TableHead className="whitespace-nowrap">Manager</TableHead>
                    <TableHead className="whitespace-nowrap">Department</TableHead>
                    <TableHead className="whitespace-nowrap">Quarter</TableHead>
                    <TableHead>Goal</TableHead>
                    <TableHead className="whitespace-nowrap">UoM</TableHead>
                    <TableHead className="whitespace-nowrap">Target</TableHead>
                    <TableHead className="whitespace-nowrap">Actual</TableHead>
                    <TableHead className="whitespace-nowrap">Score</TableHead>
                    <TableHead className="whitespace-nowrap">Status</TableHead>
                  </TableRow>
                </TableHeader>
                <TableBody>
                  {filteredRows.map((row, i) => (
                    <TableRow key={i}>
                      <TableCell className="font-medium whitespace-nowrap">{row.employee}</TableCell>
                      <TableCell className="whitespace-nowrap">{row.manager}</TableCell>
                      <TableCell className="whitespace-nowrap">{row.department}</TableCell>
                      <TableCell className="whitespace-nowrap">{row.quarter}</TableCell>
                      <TableCell className="max-w-56 truncate" title={row.goal}>{row.goal}</TableCell>
                      <TableCell className="whitespace-nowrap">{row.uom}</TableCell>
                      <TableCell className="whitespace-nowrap">{row.target}</TableCell>
                      <TableCell className="whitespace-nowrap">{row.actual}</TableCell>
                      <TableCell>
                        <ScoreBadge score={row.score} size="sm" />
                      </TableCell>
                      <TableCell>
                        <Badge variant={
                          row.status === 'completed' ? 'success' :
                          row.status === 'on_track' ? 'info' :
                          'secondary'
                        } className="text-xs whitespace-nowrap">
                          {statusLabels[row.status] ?? row.status}
                        </Badge>
                      </TableCell>
                    </TableRow>
                  ))}
                </TableBody>
              </Table>
            </div>
          )}
        </CardContent>
      </Card>
    </div>
  );
}
