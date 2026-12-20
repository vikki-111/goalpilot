import { useState, useMemo } from 'react';
import { useQuery, useMutation, useQueryClient } from '@tanstack/react-query';
import { endpoints } from '@/lib/endpoints';
import { Card, CardContent, CardHeader, CardTitle } from '@/components/ui/card';
import { Button } from '@/components/ui/button';
import { Select, SelectContent, SelectItem, SelectTrigger, SelectValue } from '@/components/ui/select';
import { Badge } from '@/components/ui/badge';
import { Alert, AlertDescription, AlertTitle } from '@/components/ui/alert';
import { Table, TableBody, TableCell, TableHead, TableHeader, TableRow } from '@/components/ui/table';
import { Skeleton } from '@/components/ui/skeleton';
import { useToast } from '@/hooks/use-toast';
import { Users, Save, Building2, AlertTriangle } from 'lucide-react';
import type { Profile, UserRole } from '@/types';

interface EditableProfile extends Profile {
  manager_name?: string;
}

export function OrgManager() {
  const { toast } = useToast();
  const queryClient = useQueryClient();
  const [editingId, setEditingId] = useState<string | null>(null);
  const [editData, setEditData] = useState<{ department: string; role: UserRole; manager_id: string | null }>({
    department: '',
    role: 'employee',
    manager_id: null,
  });

  const { data: profiles, isLoading } = useQuery({
    queryKey: ['all-profiles'],
    queryFn: async () => {
      const profiles = await endpoints.profiles.list();
      const managerMap = new Map(
        profiles.filter((p) => p.role === 'manager').map((m) => [m.id, m.full_name]),
      );
      return profiles.map((p) => ({
        ...p,
        manager_name: p.manager_id ? managerMap.get(p.manager_id) ?? '—' : '—',
      })) as EditableProfile[];
    },
  });

  const departments = Array.from(new Set(profiles?.map((p) => p.department).filter((d): d is string => Boolean(d)) ?? []));

  const incompleteProfilesCount = useMemo(() => (profiles ?? []).filter(
    (p) => !p.department && !p.manager_id && p.role !== 'admin',
  ).length, [profiles]);

  const updateProfile = useMutation({
    mutationFn: async ({ id, department, role, manager_id }: { id: string; department: string; role: UserRole; manager_id: string | null }) => {
      await endpoints.profiles.update(id, {
        department: department || undefined,
        clearDepartment: !department,
        role,
        managerId: manager_id ?? undefined,
        clearManager: !manager_id,
      });
    },
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ['all-profiles'] });
      setEditingId(null);
      toast({ title: 'Profile updated', variant: 'success' });
    },
  });

  const roleColors: Record<UserRole, 'default' | 'success' | 'info' | 'outline'> = {
    employee: 'default',
    manager: 'info',
    admin: 'success',
  };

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
        <h1 className="text-3xl font-bold tracking-tight">Org Manager</h1>
        <p className="text-muted-foreground mt-1">Manage departments, roles, and reporting structure</p>
      </div>

      {incompleteProfilesCount !== undefined && incompleteProfilesCount > 0 && (
        <Alert className="border-amber-400 bg-amber-50 text-amber-900">
          <AlertTriangle className="h-4 w-4 text-amber-600" />
          <AlertTitle className="font-semibold text-amber-900">
            {incompleteProfilesCount} user{incompleteProfilesCount > 1 ? 's' : ''} have incomplete profiles (no department or manager)
          </AlertTitle>
          <AlertDescription className="text-amber-800">
            Review and assign departments and managers below.
          </AlertDescription>
        </Alert>
      )}

      <Card>
        <CardHeader className="pb-3">
          <CardTitle className="flex items-center gap-2 text-base">
            <Building2 className="h-4 w-4" />
            Departments
          </CardTitle>
        </CardHeader>
        <CardContent>
          <div className="flex flex-wrap gap-2 items-center">
            {departments.length === 0 ? (
              <p className="text-sm text-muted-foreground">
                No departments yet. Assign one to a user below.
              </p>
            ) : (
              departments.map((dept) => (
                <Badge key={dept} variant="secondary" className="px-3 py-1.5">
                  {dept}
                </Badge>
              ))
            )}
          </div>
          <p className="text-xs text-muted-foreground mt-3">
            Departments are derived from users&apos; profiles. To add or remove one, edit the
            department field on the people below.
          </p>
        </CardContent>
      </Card>

      <Card>
        <CardHeader className="pb-3">
          <CardTitle className="flex items-center gap-2 text-base">
            <Users className="h-4 w-4" />
            All Users ({profiles?.length ?? 0})
          </CardTitle>
        </CardHeader>
        <CardContent>
          <Table>
            <TableHeader>
              <TableRow>
                <TableHead>Name</TableHead>
                <TableHead>Email</TableHead>
                <TableHead>Department</TableHead>
                <TableHead>Role</TableHead>
                <TableHead>Manager</TableHead>
                <TableHead></TableHead>
              </TableRow>
            </TableHeader>
            <TableBody>
              {profiles?.map((profile) => {
                const isEditing = editingId === profile.id;
                return (
                  <TableRow key={profile.id}>
                    <TableCell className="font-medium whitespace-nowrap">{profile.full_name}</TableCell>
                    <TableCell className="text-muted-foreground whitespace-nowrap">{profile.email}</TableCell>
                    <TableCell>
                      {isEditing ? (
                        <Select
                          value={editData.department || 'none'}
                          onValueChange={(v) => setEditData({ ...editData, department: v === 'none' ? '' : v })}
                        >
                          <SelectTrigger className="w-40 h-8">
                            <SelectValue placeholder="Select" />
                          </SelectTrigger>
                          <SelectContent>
                            <SelectItem value="none">None</SelectItem>
                            {departments.map((d) => (
                              <SelectItem key={d} value={d}>{d}</SelectItem>
                            ))}
                          </SelectContent>
                        </Select>
                      ) : (
                        <span className="flex items-center gap-1">
                          <Building2 className="h-3 w-3 text-muted-foreground" />
                          {profile.department ?? '—'}
                        </span>
                      )}
                    </TableCell>
                    <TableCell>
                      {isEditing ? (
                        <Select
                          value={editData.role}
                          onValueChange={(v) => setEditData({ ...editData, role: v as UserRole })}
                        >
                          <SelectTrigger className="w-32 h-8">
                            <SelectValue />
                          </SelectTrigger>
                          <SelectContent>
                            <SelectItem value="employee">Employee</SelectItem>
                            <SelectItem value="manager">Manager</SelectItem>
                            <SelectItem value="admin">Admin</SelectItem>
                          </SelectContent>
                        </Select>
                      ) : (
                        <Badge variant={roleColors[profile.role]} className="text-xs capitalize">
                          {profile.role}
                        </Badge>
                      )}
                    </TableCell>
                    <TableCell>
                      {isEditing ? (
                        <Select
                          value={editData.manager_id ?? 'none'}
                          onValueChange={(v) => setEditData({ ...editData, manager_id: v === 'none' ? null : v })}
                        >
                          <SelectTrigger className="w-40 h-8">
                            <SelectValue placeholder="No manager" />
                          </SelectTrigger>
                          <SelectContent>
                            <SelectItem value="none">No manager</SelectItem>
                            {profiles
                              ?.filter((p) => p.role === 'manager' && p.id !== profile.id)
                              .map((m) => (
                                <SelectItem key={m.id} value={m.id}>{m.full_name}</SelectItem>
                              ))}
                          </SelectContent>
                        </Select>
                      ) : (
                        <span className="text-muted-foreground">{profile.manager_name ?? '—'}</span>
                      )}
                    </TableCell>
                    <TableCell>
                      {isEditing ? (
                        <div className="flex gap-1">
                          <Button
                            variant="ghost"
                            size="sm"
                            onClick={() => {
                              updateProfile.mutate({
                                id: profile.id,
                                department: editData.department,
                                role: editData.role,
                                manager_id: editData.manager_id,
                              });
                            }}
                            disabled={updateProfile.isPending}
                          >
                            <Save className="h-4 w-4" />
                          </Button>
                          <Button variant="ghost" size="sm" onClick={() => setEditingId(null)}>
                            Cancel
                          </Button>
                        </div>
                      ) : (
                        <Button variant="ghost" size="sm" onClick={() => {
                          setEditingId(profile.id);
                          setEditData({
                            department: profile.department ?? '',
                            role: profile.role,
                            manager_id: profile.manager_id,
                          });
                        }}>
                          Edit
                        </Button>
                      )}
                    </TableCell>
                  </TableRow>
                );
              })}
            </TableBody>
          </Table>
        </CardContent>
      </Card>
    </div>
  );
}
