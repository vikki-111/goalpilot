import { useQuery } from '@tanstack/react-query';
import { endpoints } from '@/lib/endpoints';
import { Skeleton } from '@/components/ui/skeleton';
import { getScoreColor } from '@/lib/scoring';
import {
  LineChart, Line, XAxis, YAxis, CartesianGrid, Tooltip, Legend, ResponsiveContainer,
  PieChart, Pie, Cell, BarChart, Bar,
} from 'recharts';

const COLORS = ['#3b82f6', '#10b981', '#f59e0b', '#ef4444', '#8b5cf6', '#ec4899'];

interface QoQData {
  quarter: string;
  [key: string]: string | number | null;
}

interface HeatmapCell {
  employee: string;
  department: string;
  Q1: number | null;
  Q2: number | null;
  Q3: number | null;
  Q4: number | null;
}

export function QoQTrendChart() {
  const { data, isLoading } = useQuery({
    queryKey: ['analytics-qoq'],
    queryFn: async () => {
      const rows = await endpoints.analytics.qoq();
      // The chart expects quarter + one numeric field per department.
      return rows.map((row) => ({ quarter: row.quarter, ...row.scores })) as QoQData[];
    },
  });

  if (isLoading) return <Skeleton className="h-64 w-full" />;
  if (!data?.length) return <p className="text-muted-foreground text-sm">No trend data available.</p>;

  const departments = Object.keys(data[0]).filter((k) => k !== 'quarter');

  return (
    <ResponsiveContainer width="100%" height={300}>
      <LineChart data={data}>
        <CartesianGrid strokeDasharray="3 3" />
        <XAxis dataKey="quarter" />
        <YAxis domain={[0, 150]} label={{ value: 'Avg Score %', angle: -90, position: 'insideLeft' }} />
        <Tooltip />
        <Legend />
        {departments.map((dept, i) => (
          <Line key={dept} type="monotone" dataKey={dept} stroke={COLORS[i % COLORS.length]} strokeWidth={2} dot={{ r: 4 }} connectNulls={false} />
        ))}
      </LineChart>
    </ResponsiveContainer>
  );
}

export function CompletionHeatmap() {
  const { data, isLoading } = useQuery({
    queryKey: ['analytics-heatmap'],
    queryFn: async () => {
      const rows = await endpoints.analytics.heatmap();
      return rows.map((r) => ({
        employee: r.employee,
        department: r.department,
        Q1: r.q1, Q2: r.q2, Q3: r.q3, Q4: r.q4,
      })) as HeatmapCell[];
    },
  });

  if (isLoading) return <Skeleton className="h-48 w-full" />;
  if (!data?.length) return <p className="text-muted-foreground text-sm">No heatmap data available.</p>;

  const quarters: (keyof HeatmapCell)[] = ['Q1', 'Q2', 'Q3', 'Q4'];

  return (
    <div className="overflow-x-auto">
      <table className="w-full text-sm">
        <thead>
          <tr>
            <th className="text-left p-2 font-medium">Employee</th>
            {quarters.map((q) => (
              <th key={q} className="p-2 text-center font-medium">{q}</th>
            ))}
          </tr>
        </thead>
        <tbody>
          {data.map((row) => (
            <tr key={row.employee}>
              <td className="p-2">
                <div>
                  <p className="font-medium">{row.employee}</p>
                  <p className="text-xs text-muted-foreground">{row.department}</p>
                </div>
              </td>
              {quarters.map((q) => {
                const score = row[q] as number | null;
                return (
                  <td key={q} className="p-2 text-center">
                    {score !== null ? (
                      <div
                        className={`inline-flex items-center justify-center w-12 h-8 rounded-md text-xs font-semibold ${getScoreColor(score)}`}
                        title={`${row.employee} - ${q}: ${score}%`}
                      >
                        {score}%
                      </div>
                    ) : (
                      <span className="text-muted-foreground">&mdash;</span>
                    )}
                  </td>
                );
              })}
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  );
}

export function GoalDistributionChart() {
  const { data, isLoading } = useQuery({
    queryKey: ['analytics-distribution'],
    queryFn: () => endpoints.analytics.distribution(),
  });

  if (isLoading) return <Skeleton className="h-64 w-full" />;
  if (!data) return <p className="text-muted-foreground text-sm">No distribution data available.</p>;

  return (
    <div className="grid gap-4 md:grid-cols-2">
      <div>
        <h4 className="text-sm font-medium mb-2">By Thrust Area</h4>
        <ResponsiveContainer width="100%" height={250}>
          <PieChart>
            <Pie
              data={data.byThrust}
              cx="50%"
              cy="50%"
              labelLine={false}
              outerRadius={80}
              fill="#8884d8"
              dataKey="value"
            >
              {data.byThrust.map((_, i) => (
                <Cell key={i} fill={COLORS[i % COLORS.length]} />
              ))}
            </Pie>
            <Tooltip />
            <Legend />
          </PieChart>
        </ResponsiveContainer>
      </div>
      <div>
        <h4 className="text-sm font-medium mb-2">By UoM Type</h4>
        <ResponsiveContainer width="100%" height={250}>
          <BarChart data={data.byUom}>
            <CartesianGrid strokeDasharray="3 3" />
            <XAxis dataKey="name" />
            <YAxis allowDecimals={false} />
            <Tooltip />
            <Bar dataKey="value" fill="#3b82f6" radius={[4, 4, 0, 0]} />
          </BarChart>
        </ResponsiveContainer>
      </div>
    </div>
  );
}

export function ManagerEffectivenessChart() {
  const { data, isLoading } = useQuery({
    queryKey: ['analytics-manager-effectiveness'],
    queryFn: () => endpoints.analytics.managerEffectiveness(),
  });

  if (isLoading) return <Skeleton className="h-64 w-full" />;
  if (!data?.length) return <p className="text-muted-foreground text-sm">No manager data available.</p>;

  return (
    <ResponsiveContainer width="100%" height={300}>
      <BarChart data={data} layout="vertical">
        <CartesianGrid strokeDasharray="3 3" />
        <XAxis type="number" domain={[0, 100]} label={{ value: 'Completion %', position: 'insideBottom', offset: -5 }} />
        <YAxis type="category" dataKey="name" width={120} />
        <Tooltip />
        <Bar dataKey="percentage" radius={[0, 4, 4, 0]} minPointSize={3}>
          {data.map((entry, i) => (
            <Cell key={i} fill={entry.percentage >= 80 ? '#10b981' : entry.percentage >= 50 ? '#f59e0b' : '#ef4444'} />
          ))}
        </Bar>
      </BarChart>
    </ResponsiveContainer>
  );
}
