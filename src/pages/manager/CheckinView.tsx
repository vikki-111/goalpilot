import { useState } from 'react';
import { useQuery } from '@tanstack/react-query';
import { endpoints } from '@/lib/endpoints';
import { useAuth } from '@/hooks/useAuth';
import { useActiveCycle } from '@/hooks/useGoalSheet';
import { useAddCheckinComment } from '@/hooks/useAchievements';
import { CheckinModal } from '@/components/checkins/CheckinModal';
import { ScoreBadge } from '@/components/checkins/ScoreBadge';
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from '@/components/ui/card';
import { Button } from '@/components/ui/button';
import { Select, SelectContent, SelectItem, SelectTrigger, SelectValue } from '@/components/ui/select';
import { Progress } from '@/components/ui/progress';
import { Skeleton } from '@/components/ui/skeleton';
import { Table, TableBody, TableCell, TableHead, TableHeader, TableRow } from '@/components/ui/table';
import { Badge } from '@/components/ui/badge';
import { MessageSquare, Users } from 'lucide-react';
import { getQuarterLabel } from '@/lib/cycle';
import type { CheckinStatus, Quarter } from '@/types';

const QUARTERS: Quarter[] = ['Q1', 'Q2', 'Q3', 'Q4'];

const STATUS_LABELS: Record<CheckinStatus, string> = {
  not_started: 'Not Started',
  on_track: 'On Track',
  completed: 'Completed',
};

export function CheckinView() {
  const { profile } = useAuth();
  const [selectedEmployee, setSelectedEmployee] = useState<string>('');
  const [selectedQuarter, setSelectedQuarter] = useState<Quarter>('Q1');
  const [commentModal, setCommentModal] = useState<{ open: boolean; achievementId: string }>({
    open: false,
    achievementId: '',
  });

  const { data: cycle } = useActiveCycle();
  const addComment = useAddCheckinComment();

  const { data: team, isLoading: teamLoading } = useQuery({
    queryKey: ['manager-reports', profile?.id],
    queryFn: () => endpoints.profiles.employees(),
    enabled: !!profile,
  });

  const { data: detail, isLoading: detailLoading } = useQuery({
    queryKey: ['checkin-detail', selectedEmployee, cycle?.id, selectedQuarter],
    queryFn: () => endpoints.dashboard.checkinDetail(selectedEmployee, cycle!.id, selectedQuarter),
    enabled: !!selectedEmployee && !!cycle,
  });

  const weightedScore = (() => {
    if (!detail) return null;
    let totalScore = 0;
    let totalWeight = 0;
    for (const goal of detail.goals) {
      const score = goal.achievement?.score;
      if (score !== null && score !== undefined) {
        totalScore += score * goal.weightage;
        totalWeight += goal.weightage;
      }
    }
    return totalWeight > 0 ? totalScore / totalWeight : null;
  })();

  if (teamLoading) {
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
        <h1 className="text-3xl font-bold tracking-tight">Check-ins</h1>
        <p className="text-muted-foreground mt-1">Track team progress and add feedback</p>
      </div>

      <div className="flex flex-wrap gap-4">
        <Select value={selectedEmployee} onValueChange={setSelectedEmployee}>
          <SelectTrigger className="w-64">
            <SelectValue placeholder="Select team member" />
          </SelectTrigger>
          <SelectContent>
            {team?.map((employee) => (
              <SelectItem key={employee.id} value={employee.id}>
                {employee.full_name}
              </SelectItem>
            ))}
          </SelectContent>
        </Select>

        <Select value={selectedQuarter} onValueChange={(v) => setSelectedQuarter(v as Quarter)}>
          <SelectTrigger className="w-48">
            <SelectValue />
          </SelectTrigger>
          <SelectContent>
            {QUARTERS.map((q) => (
              <SelectItem key={q} value={q}>{getQuarterLabel(q)}</SelectItem>
            ))}
          </SelectContent>
        </Select>
      </div>

      {team?.length === 0 && (
        <Card>
          <CardContent className="flex flex-col items-center justify-center py-12 text-center">
            <Users className="h-12 w-12 text-muted-foreground/50 mb-4" />
            <h3 className="text-lg font-medium">No team members</h3>
            <p className="text-muted-foreground text-sm mt-1">
              You don&apos;t have any direct reports.
            </p>
          </CardContent>
        </Card>
      )}

      {!selectedEmployee && team && team.length > 0 && (
        <Card>
          <CardContent className="py-12 text-center">
            <p className="text-muted-foreground">Select a team member to view their check-ins.</p>
          </CardContent>
        </Card>
      )}

      {detailLoading && selectedEmployee && (
        <Skeleton className="h-64 w-full" />
      )}

      {detail && (
        <>
          {weightedScore !== null && (
            <Card>
              <CardHeader className="pb-3">
                <div className="flex items-center justify-between">
                  <CardTitle className="text-base">Overall Progress</CardTitle>
                  <ScoreBadge score={weightedScore} size="lg" />
                </div>
              </CardHeader>
              <CardContent>
                <Progress value={Math.min(weightedScore, 100)} className="h-3" />
                <p className="text-xs text-muted-foreground mt-2">
                  Weighted average score for {getQuarterLabel(selectedQuarter)}
                </p>
              </CardContent>
            </Card>
          )}

          <Card>
            <CardHeader>
              <CardTitle className="text-base">Goals &amp; Achievements</CardTitle>
              <CardDescription>
                {detail.employee_name} &middot; {detail.department}
              </CardDescription>
            </CardHeader>
            <CardContent>
              <Table>
                <TableHeader>
                  <TableRow>
                    <TableHead>Goal</TableHead>
                    <TableHead>UoM</TableHead>
                    <TableHead>Target</TableHead>
                    <TableHead>Actual</TableHead>
                    <TableHead>Score</TableHead>
                    <TableHead>Status</TableHead>
                    <TableHead>Comment</TableHead>
                  </TableRow>
                </TableHeader>
                <TableBody>
                  {detail.goals.map((goal) => {
                    const achievement = goal.achievement;
                    return (
                      <TableRow key={goal.id}>
                        <TableCell className="font-medium max-w-64 truncate" title={goal.title}>
                          {goal.title}
                        </TableCell>
                        <TableCell className="text-xs">{goal.uom_type}</TableCell>
                        <TableCell>
                          {goal.uom_type === 'timeline' ? goal.target_date : goal.target_value ?? '—'}
                        </TableCell>
                        <TableCell>
                          {achievement
                            ? (goal.uom_type === 'timeline'
                                ? achievement.actual_date
                                : achievement.actual_value?.toString()) ?? '—'
                            : '—'}
                        </TableCell>
                        <TableCell>
                          {achievement?.score !== null && achievement?.score !== undefined ? (
                            <ScoreBadge score={achievement.score} size="sm" />
                          ) : (
                            <span className="text-xs text-muted-foreground">—</span>
                          )}
                        </TableCell>
                        <TableCell>
                          <Badge
                            variant={
                              achievement?.status === 'completed' ? 'success' :
                              achievement?.status === 'on_track' ? 'info' : 'secondary'
                            }
                            className="text-xs"
                          >
                            {STATUS_LABELS[achievement?.status ?? 'not_started']}
                          </Badge>
                        </TableCell>
                        <TableCell>
                          <Button
                            variant="ghost"
                            size="sm"
                            onClick={() => setCommentModal({ open: true, achievementId: achievement?.id ?? '' })}
                            disabled={!achievement}
                          >
                            <MessageSquare className="h-4 w-4" />
                          </Button>
                        </TableCell>
                      </TableRow>
                    );
                  })}
                </TableBody>
              </Table>
            </CardContent>
          </Card>
        </>
      )}

      <CheckinModal
        open={commentModal.open}
        onOpenChange={(open) => setCommentModal({ ...commentModal, open })}
        onSave={async (comment) => {
          await addComment.mutateAsync({
            achievementId: commentModal.achievementId,
            comment,
          });
        }}
      />
    </div>
  );
}
