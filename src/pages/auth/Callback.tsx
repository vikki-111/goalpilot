import { useEffect } from 'react';
import { useNavigate } from 'react-router-dom';
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from '@/components/ui/card';
import { Button } from '@/components/ui/button';
import { Info } from 'lucide-react';

/**
 * Azure AD SSO used to complete here via Supabase's OAuth broker. The backend now issues
 * its own JWTs, and Entra ID federation is not implemented server-side yet, so this route
 * is retained to explain the state instead of silently failing.
 */
export function AuthCallback() {
  const navigate = useNavigate();

  useEffect(() => {
    const timer = setTimeout(() => navigate('/login', { replace: true }), 6000);
    return () => clearTimeout(timer);
  }, [navigate]);

  return (
    <div className="flex min-h-screen items-center justify-center bg-muted/30 p-4">
      <Card className="w-full max-w-md">
        <CardHeader className="text-center">
          <div className="flex justify-center mb-2">
            <Info className="h-10 w-10 text-muted-foreground" />
          </div>
          <CardTitle>Microsoft sign-in is not configured</CardTitle>
          <CardDescription>
            This deployment uses email and password accounts against the GoalPilot API.
          </CardDescription>
        </CardHeader>
        <CardContent className="space-y-4 text-center">
          <p className="text-sm text-muted-foreground">
            Entra ID federation needs a server-side OAuth flow, which the backend does not
            implement yet. Use the demo accounts on the sign-in page instead.
          </p>
          <Button onClick={() => navigate('/login')}>Return to Login</Button>
        </CardContent>
      </Card>
    </div>
  );
}
