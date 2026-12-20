import { lazy, Suspense } from 'react';
import { BrowserRouter, Routes, Route, Navigate } from 'react-router-dom';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { AppShell, ProtectedRoute } from '@/components/layout/AppShell';
import { Login } from '@/pages/auth/Login';
import { AuthCallback } from '@/pages/auth/Callback';
import { Dashboard } from '@/pages/Dashboard';
import { Toaster } from '@/components/ui/toaster';
import { useAuth } from '@/hooks/useAuth';

/**
 * Route-level code splitting: the employee, manager and admin portals (and the heavy
 * charting/export libraries they pull in) load only when that portal is visited.
 */
const TeamDashboard = lazy(() => import('@/pages/manager/TeamDashboard').then(m => ({ default: m.TeamDashboard })));
const MyGoals = lazy(() => import('@/pages/employee/MyGoals').then(m => ({ default: m.MyGoals })));
const MyAchievements = lazy(() => import('@/pages/employee/MyAchievements').then(m => ({ default: m.MyAchievements })));
const ApprovalQueue = lazy(() => import('@/pages/manager/ApprovalQueue').then(m => ({ default: m.ApprovalQueue })));
const ApprovalDetail = lazy(() => import('@/pages/manager/ApprovalDetail').then(m => ({ default: m.ApprovalDetail })));
const CheckinView = lazy(() => import('@/pages/manager/CheckinView').then(m => ({ default: m.CheckinView })));
const CycleManager = lazy(() => import('@/pages/admin/CycleManager').then(m => ({ default: m.CycleManager })));
const OrgManager = lazy(() => import('@/pages/admin/OrgManager').then(m => ({ default: m.OrgManager })));
const AdminCheckins = lazy(() => import('@/pages/admin/AdminCheckins').then(m => ({ default: m.AdminCheckins })));
const AdminUnlock = lazy(() => import('@/pages/admin/AdminUnlock').then(m => ({ default: m.AdminUnlock })));
const EscalationRules = lazy(() => import('@/pages/admin/EscalationRules').then(m => ({ default: m.EscalationRules })));
const EscalationLog = lazy(() => import('@/pages/admin/EscalationLog').then(m => ({ default: m.EscalationLog })));
const SharedGoalPush = lazy(() => import('@/pages/admin/SharedGoalPush').then(m => ({ default: m.SharedGoalPush })));
const Reports = lazy(() => import('@/pages/admin/Reports').then(m => ({ default: m.Reports })));
const AuditLog = lazy(() => import('@/pages/admin/AuditLog').then(m => ({ default: m.AuditLog })));
const Analytics = lazy(() => import('@/pages/admin/Analytics').then(m => ({ default: m.Analytics })));
const AdminDashboard = lazy(() => import('@/pages/admin/AdminDashboard').then(m => ({ default: m.AdminDashboard })));

function RoleDashboard() {
  const { role } = useAuth();
  if (role === 'manager') return <TeamDashboard />;
  if (role === 'admin') return <AdminDashboard />;
  return <Dashboard />;
}

function RouteFallback() {
  return (
    <div className="flex h-64 items-center justify-center">
      <div className="h-8 w-8 animate-spin rounded-full border-4 border-primary border-t-transparent" />
    </div>
  );
}

const queryClient = new QueryClient({
  defaultOptions: {
    queries: {
      retry: 1,
      refetchOnWindowFocus: false,
    },
  },
});

export default function App() {
  return (
    <QueryClientProvider client={queryClient}>
      <BrowserRouter>
        <Suspense fallback={<RouteFallback />}>
          <Routes>
            <Route path="/login" element={<Login />} />
            <Route path="/auth/callback" element={<AuthCallback />} />

            <Route element={<ProtectedRoute allowedRoles={['employee', 'manager', 'admin']} />}>
              <Route element={<AppShell />}>
                <Route path="/dashboard" element={<RoleDashboard />} />

                <Route element={<ProtectedRoute allowedRoles={['employee']} />}>
                  <Route path="/employee/goals" element={<MyGoals />} />
                  <Route path="/employee/achievements" element={<MyAchievements />} />
                </Route>

                <Route element={<ProtectedRoute allowedRoles={['manager', 'admin']} />}>
                  <Route path="/manager/approvals" element={<ApprovalQueue />} />
                  <Route path="/manager/approvals/:sheetId" element={<ApprovalDetail />} />
                  <Route path="/manager/checkins" element={<CheckinView />} />
                </Route>

                <Route element={<ProtectedRoute allowedRoles={['admin']} />}>
                  <Route path="/admin/cycles" element={<CycleManager />} />
                  <Route path="/admin/org" element={<OrgManager />} />
                  <Route path="/admin/checkins" element={<AdminCheckins />} />
                  <Route path="/admin/unlock" element={<AdminUnlock />} />
                  <Route path="/admin/escalation-rules" element={<EscalationRules />} />
                  <Route path="/admin/escalation-log" element={<EscalationLog />} />
                  <Route path="/admin/shared-goals" element={<SharedGoalPush />} />
                  <Route path="/admin/reports" element={<Reports />} />
                  <Route path="/admin/audit" element={<AuditLog />} />
                  <Route path="/admin/analytics" element={<Analytics />} />
                </Route>
              </Route>
            </Route>

            <Route path="*" element={<Navigate to="/login" replace />} />
          </Routes>
        </Suspense>
        <Toaster />
      </BrowserRouter>
    </QueryClientProvider>
  );
}
