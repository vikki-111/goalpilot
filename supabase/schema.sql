-- =====================================================
-- GoalPilot — LEGACY Supabase schema (NOT APPLIED)
--
-- This file documents the previous Supabase deployment and the SQL hardening
-- (privilege-escalation trigger, approval guard, unforgeable audit log) that was
-- validated against Postgres 16 with a stub auth schema.
--
-- It is NOT applied to the database the Spring Boot API owns: it depends on
-- auth.users/auth.uid(), which only exist inside Supabase. The schema of record is
-- backend/src/main/resources/db/migration/V1__schema.sql, and the authorization
-- rules of record are backend/.../security/SecurityService.java.
--
-- Do not extend this file. If a Supabase deployment is reintroduced, move it back
-- to being the canonical source in the same change.
-- =====================================================

-- ENUMS
create type user_role as enum ('employee', 'manager', 'admin');
create type uom_type as enum ('min', 'max', 'timeline', 'zero');
create type goal_status as enum ('draft', 'submitted', 'approved', 'returned', 'locked');
create type checkin_status as enum ('not_started', 'on_track', 'completed');
create type quarter as enum ('Q1', 'Q2', 'Q3', 'Q4');

-- USERS (extends Supabase auth.users)
create table profiles (
  id uuid primary key references auth.users(id) on delete cascade,
  full_name text not null,
  email text not null unique,
  role user_role not null default 'employee',
  department text,
  manager_id uuid references profiles(id),
  created_at timestamptz default now()
);

-- GOAL CYCLES
create table cycles (
  id uuid primary key default gen_random_uuid(),
  year int not null,
  label text not null,
  goal_setting_opens date not null,
  q1_opens date not null,
  q2_opens date not null,
  q3_opens date not null,
  q4_opens date not null,
  is_active boolean default true,
  created_at timestamptz default now()
);

-- THRUST AREAS
create table thrust_areas (
  id uuid primary key default gen_random_uuid(),
  name text not null,
  cycle_id uuid references cycles(id) on delete cascade,
  created_at timestamptz default now()
);

-- GOAL SHEETS
create table goal_sheets (
  id uuid primary key default gen_random_uuid(),
  employee_id uuid references profiles(id) on delete cascade,
  cycle_id uuid references cycles(id) on delete cascade,
  status goal_status default 'draft',
  submitted_at timestamptz,
  approved_at timestamptz,
  approved_by uuid references profiles(id),
  manager_comment text,
  locked_at timestamptz,
  created_at timestamptz default now(),
  unique(employee_id, cycle_id)
);

-- GOALS
create table goals (
  id uuid primary key default gen_random_uuid(),
  sheet_id uuid references goal_sheets(id) on delete cascade,
  thrust_area_id uuid references thrust_areas(id),
  title text not null,
  description text,
  uom_type uom_type not null,
  target_value numeric,
  target_date date,
  weightage numeric not null check (weightage >= 10 and weightage <= 100),
  is_shared boolean default false,
  shared_parent_id uuid references goals(id),
  is_readonly_title boolean default false,
  sort_order int default 0,
  created_at timestamptz default now()
);

-- QUARTERLY ACHIEVEMENTS
create table achievements (
  id uuid primary key default gen_random_uuid(),
  goal_id uuid references goals(id) on delete cascade,
  quarter quarter not null,
  cycle_id uuid references cycles(id),
  actual_value numeric,
  actual_date date,
  status checkin_status default 'not_started',
  score numeric,
  employee_note text,
  submitted_at timestamptz,
  created_at timestamptz default now(),
  unique(goal_id, quarter, cycle_id)
);

-- MANAGER CHECK-IN COMMENTS
create table checkin_comments (
  id uuid primary key default gen_random_uuid(),
  achievement_id uuid references achievements(id) on delete cascade,
  manager_id uuid references profiles(id),
  comment text not null,
  created_at timestamptz default now()
);

-- AUDIT LOG
create table audit_log (
  id uuid primary key default gen_random_uuid(),
  actor_id uuid references profiles(id),
  entity_type text not null,
  entity_id uuid not null,
  action text not null,
  before_state jsonb,
  after_state jsonb,
  created_at timestamptz default now()
);

-- ESCALATION RULES (admin-managed thresholds for runEscalationScan)
create table escalation_rules (
  id uuid primary key default gen_random_uuid(),
  rule_type text not null check (rule_type in (
    'goal_not_submitted',
    'goal_not_approved',
    'checkin_not_completed'
  )),
  threshold_days int not null check (threshold_days > 0),
  is_active boolean not null default true,
  created_at timestamptz default now(),
  unique (rule_type)
);

-- ESCALATION LOG (one live row per rule/employee/cycle/quarter; level only increases)
create table escalation_log (
  id uuid primary key default gen_random_uuid(),
  rule_type text not null check (rule_type in (
    'goal_not_submitted',
    'goal_not_approved',
    'checkin_not_completed'
  )),
  employee_id uuid not null references profiles(id) on delete cascade,
  manager_id uuid references profiles(id) on delete set null,
  cycle_id uuid not null references cycles(id) on delete cascade,
  quarter quarter,
  escalation_level int not null default 1 check (escalation_level between 1 and 3),
  resolved boolean not null default false,
  created_at timestamptz default now()
);

-- One live row per (rule, employee, cycle, quarter). Postgres treats NULLs as distinct
-- in unique constraints, so the cycle-level case needs its own partial index.
create unique index escalation_log_key_quarter on escalation_log(rule_type, employee_id, cycle_id, quarter)
  where quarter is not null;
create unique index escalation_log_key_no_quarter on escalation_log(rule_type, employee_id, cycle_id)
  where quarter is null;

-- =====================================================
-- INDEXES
-- =====================================================
create index idx_profiles_manager on profiles(manager_id);
create index idx_goal_sheets_employee on goal_sheets(employee_id);
create index idx_goal_sheets_cycle on goal_sheets(cycle_id);
create index idx_goal_sheets_status on goal_sheets(status);
create index idx_goals_sheet on goals(sheet_id);
create index idx_goals_thrust on goals(thrust_area_id);
create index idx_achievements_goal on achievements(goal_id);
create index idx_achievements_quarter on achievements(quarter);
create index idx_achievements_cycle on achievements(cycle_id);
create index idx_checkin_comments_achievement on checkin_comments(achievement_id);
create index idx_audit_log_entity on audit_log(entity_type, entity_id);
create index idx_escalation_log_employee on escalation_log(employee_id);
create index idx_escalation_log_cycle on escalation_log(cycle_id);
create index idx_escalation_log_open on escalation_log(resolved) where resolved = false;

-- =====================================================
-- ROW LEVEL SECURITY
-- =====================================================

-- Profiles
-- SECURITY DEFINER helper: policies on profiles cannot query profiles directly
-- (infinite RLS recursion), so admin checks go through this function.
create or replace function public.is_admin()
returns boolean
language sql
stable
security definer
set search_path = public, pg_temp
as $$
  select exists (
    select 1 from profiles where id = auth.uid() and role = 'admin'
  );
$$;

alter table profiles enable row level security;
create policy "profiles_select_all" on profiles
  for select using (true);
-- Only the default role may be self-assigned on insert; admins/manager promotion
-- happens server-side (see handle_new_user + prevent_profile_privilege_escalation).
create policy "profiles_insert_own" on profiles
  for insert with check (
    auth.uid() = id
    and role = 'employee'
    and manager_id is null
  );
create policy "profiles_update_own" on profiles
  for update using (auth.uid() = id);
-- Admins manage role, manager_id and department for everyone (OrgManager).
create policy "profiles_admin_update" on profiles
  for update using (public.is_admin()) with check (public.is_admin());

-- Goal sheets
-- Split per-operation so the UPDATE check can enforce the approval gate centrally
-- (see goal_sheets_guard_approval). SELECT visibility is unchanged from the old
-- "goal_sheet_all" policy.
alter table goal_sheets enable row level security;

create policy "goal_sheets_select" on goal_sheets
  for select using (
    employee_id = auth.uid()
    or public.is_admin()
    or exists (
      select 1 from profiles mgr
      where mgr.id = auth.uid()
      and mgr.role = 'manager'
      and mgr.id = (select manager_id from profiles where id = employee_id)
    )
  );

create policy "goal_sheets_insert" on goal_sheets
  for insert with check (
    employee_id = auth.uid()
    and status in ('draft', 'submitted')
    and approved_by is null
    and approved_at is null
    and locked_at is null
  );

create policy "goal_sheets_update" on goal_sheets
  for update using (
    employee_id = auth.uid()
    or exists (
      select 1 from profiles p
      where p.id = auth.uid()
      and p.role = 'admin'
    )
    or exists (
      select 1 from profiles mgr
      where mgr.id = auth.uid()
      and mgr.role = 'manager'
      and mgr.id = (select manager_id from profiles where id = employee_id)
    )
  ) with check (
    -- Status-transition legality (approval, unlock, etc.) is enforced by
    -- goal_sheets_guard_approval(); this check only pins ownership.
    employee_id = auth.uid()
    or exists (
      select 1 from profiles p
      where p.id = auth.uid()
      and p.role = 'admin'
    )
    or exists (
      select 1 from profiles mgr
      where mgr.id = auth.uid()
      and mgr.role = 'manager'
      and mgr.id = (select manager_id from profiles where id = employee_id)
    )
  );

create policy "goal_sheets_delete" on goal_sheets
  for delete using (
    employee_id = auth.uid()
    or exists (
      select 1 from profiles p
      where p.id = auth.uid()
      and p.role = 'admin'
    )
  );

-- Goals
alter table goals enable row level security;
create policy "goals_all" on goals
  for all using (
    exists (
      select 1 from goal_sheets gs
      where gs.id = sheet_id
      and (
        gs.employee_id = auth.uid()
        or exists (
          select 1 from profiles p
          where p.id = auth.uid()
          and p.role = 'admin'
        )
        or exists (
          select 1 from profiles mgr
          where mgr.id = auth.uid()
          and mgr.role = 'manager'
          and mgr.id = (select manager_id from profiles where id = gs.employee_id)
        )
      )
    )
  );

-- Achievements
alter table achievements enable row level security;
create policy "achievements_all" on achievements
  for all using (
    exists (
      select 1 from goals g
      join goal_sheets gs on gs.id = g.sheet_id
      where g.id = goal_id
      and (
        gs.employee_id = auth.uid()
        or exists (
          select 1 from profiles p
          where p.id = auth.uid()
          and p.role = 'admin'
        )
        or exists (
          select 1 from profiles mgr
          where mgr.id = auth.uid()
          and mgr.role = 'manager'
          and mgr.id = (select manager_id from profiles where id = gs.employee_id)
        )
      )
    )
  );

-- Cycles (everyone reads, admin writes)
alter table cycles enable row level security;
create policy "cycles_select" on cycles for select using (true);
create policy "cycles_admin" on cycles
  for all using (
    exists (select 1 from profiles where id = auth.uid() and role = 'admin')
  );

-- Thrust areas (everyone reads, admin writes)
alter table thrust_areas enable row level security;
create policy "thrust_areas_select" on thrust_areas for select using (true);
create policy "thrust_areas_admin" on thrust_areas
  for all using (
    exists (select 1 from profiles where id = auth.uid() and role = 'admin')
  );

-- Check-in comments
alter table checkin_comments enable row level security;
create policy "checkin_comments_all" on checkin_comments
  for all using (
    exists (
      select 1 from achievements a
      join goals g on g.id = a.goal_id
      join goal_sheets gs on gs.id = g.sheet_id
      where a.id = achievement_id
      and (
        gs.employee_id = auth.uid()
        or exists (
          select 1 from profiles p
          where p.id = auth.uid()
          and p.role = 'admin'
        )
        or exists (
          select 1 from profiles mgr
          where mgr.id = auth.uid()
          and mgr.role = 'manager'
          and mgr.id = (select manager_id from profiles where id = gs.employee_id)
        )
      )
    )
  );

-- Audit log (admin only)
alter table audit_log enable row level security;
create policy "audit_admin_only" on audit_log
  for select using (
    exists (select 1 from profiles where id = auth.uid() and role = 'admin')
  );
create policy "audit_insert" on audit_log
  for insert with check (false);

-- Escalation rules (everyone reads, admin writes)
alter table escalation_rules enable row level security;
create policy "escalation_rules_select" on escalation_rules
  for select using (true);
create policy "escalation_rules_admin" on escalation_rules
  for all using (public.is_admin());

-- Escalation log: admin full access; employees see their own; managers see reports'
alter table escalation_log enable row level security;
create policy "escalation_log_select" on escalation_log
  for select using (
    employee_id = auth.uid()
    or public.is_admin()
    or exists (
      select 1 from profiles mgr
      join profiles emp on emp.manager_id = mgr.id
      where mgr.id = auth.uid()
      and mgr.role = 'manager'
      and emp.id = escalation_log.employee_id
    )
  );
create policy "escalation_log_admin_insert" on escalation_log
  for insert with check (public.is_admin());
create policy "escalation_log_admin_update" on escalation_log
  for update using (public.is_admin()) with check (public.is_admin());

-- =====================================================
-- TRIGGERS
-- =====================================================

-- Privilege-escalation guard: ordinary columns stay self-service, but role and
-- manager_id may only change under admin privilege. SECURITY DEFINER bypasses RLS,
-- which also side-steps the recursion of querying profiles inside a profiles policy.
-- A null auth.uid() means service role / migration and is allowed through.
create or replace function prevent_profile_privilege_escalation()
returns trigger
language plpgsql
security definer
set search_path = public, pg_temp
as $$
begin
  if auth.uid() is null then
    return new;
  end if;

  if (new.role is distinct from old.role
      or new.manager_id is distinct from old.manager_id)
     and not exists (
       select 1 from profiles p where p.id = auth.uid() and p.role = 'admin'
     )
  then
    raise exception 'Only admins may change role or manager_id';
  end if;
  return new;
end;
$$;

create trigger profiles_no_escalation
before update on profiles
for each row execute function prevent_profile_privilege_escalation();

-- Approval guard: only the employee's manager (or an admin) may approve a sheet,
-- and only through a real submitted -> approved transition. Managers may also
-- return a submitted sheet for rework. All other status/ownership changes must be
-- performed by an admin (e.g. the unlock flow), which also covers employee submits.
create or replace function goal_sheets_guard_approval()
returns trigger
language plpgsql
security definer
set search_path = public, pg_temp
as $$
declare
  v_actor_id uuid := auth.uid();
  v_actor_role user_role;
  v_is_employee boolean := false;
  v_is_manager boolean := false;
  v_is_admin boolean := false;
begin
  -- Service role / migration: allow everything.
  if v_actor_id is null then
    return new;
  end if;

  select role into v_actor_role from profiles where id = v_actor_id;
  v_is_admin := v_actor_role = 'admin';
  v_is_employee := old.employee_id = v_actor_id;

  select exists (
    select 1
    from profiles emp
    join profiles mgr on mgr.id = emp.manager_id
    where emp.id = old.employee_id
      and mgr.id = v_actor_id
      and mgr.role = 'manager'
  ) into v_is_manager;

  if new.employee_id is distinct from old.employee_id then
    raise exception 'employee_id may not be changed';
  end if;

  if new.status is distinct from old.status then
    if old.status in ('draft', 'returned') and new.status = 'submitted' then
      -- Employee submitting their own sheet.
      if not v_is_employee and not coalesce(v_is_admin, false) then
        raise exception 'Only the employee may submit their goal sheet';
      end if;
    elsif old.status = 'submitted' and new.status = 'approved' then
      if not coalesce(v_is_manager, false) and not coalesce(v_is_admin, false) then
        raise exception 'Only the employee''s manager or an admin may approve a goal sheet';
      end if;
    elsif old.status = 'submitted' and new.status = 'returned' then
      if not coalesce(v_is_manager, false) and not coalesce(v_is_admin, false) then
        raise exception 'Only the employee''s manager or an admin may return a goal sheet';
      end if;
    elsif not coalesce(v_is_admin, false) then
      raise exception 'Only an admin may move a goal sheet from % to %', old.status, new.status;
    end if;
  end if;

  -- Employees may never stamp approval metadata on their own sheet.
  if v_is_employee and not coalesce(v_is_admin, false)
     and (new.approved_by is distinct from old.approved_by
          or new.approved_at is distinct from old.approved_at)
  then
    raise exception 'Only a manager or admin may record approval metadata';
  end if;

  return new;
end;
$$;

create trigger goal_sheets_guard_approval
before update on goal_sheets
for each row execute function goal_sheets_guard_approval();

-- Post-lock audit log trigger.
-- goals has no locked_at column, so its lock state is resolved through
-- goal_sheets.locked_at. A row is audited iff the entity (or the sheet that owns
-- a goal) is locked at the time of the change.
create or replace function log_post_lock_changes()
returns trigger
language plpgsql security definer
set search_path = public, pg_temp
as $$
declare
  v_locked_at timestamptz;
begin
  if tg_table_name = 'goal_sheets' then
    v_locked_at := old.locked_at;
  elsif tg_table_name = 'goals' then
    select gs.locked_at into v_locked_at
    from goal_sheets gs
    where gs.id = old.sheet_id;
  end if;

  if v_locked_at is not null then
    insert into audit_log (actor_id, entity_type, entity_id, action, before_state, after_state)
    values (auth.uid(), tg_table_name, new.id, 'update', to_jsonb(old), to_jsonb(new));
  end if;
  return new;
end;
$$;

create trigger goals_audit_trigger
after update on goals
for each row execute function log_post_lock_changes();

create trigger goal_sheets_audit_trigger
after update on goal_sheets
for each row execute function log_post_lock_changes();

-- =====================================================
-- TRIGGER: Sync shared goal achievements
-- =====================================================
create or replace function sync_shared_achievements()
returns trigger
language plpgsql
security definer
set search_path = public, pg_temp
as $$
declare
  v_goal_id uuid;
  v_shared_parent uuid;
  v_quarter quarter;
  v_cycle_id uuid;
begin
  v_goal_id := (select goal_id from achievements where id = new.id);
  v_shared_parent := (select shared_parent_id from goals where id = v_goal_id);
  v_quarter := new.quarter;
  v_cycle_id := new.cycle_id;

  if v_shared_parent is not null and (
    (old.actual_value is distinct from new.actual_value) or
    (old.actual_date is distinct from new.actual_date) or
    (old.status is distinct from new.status) or
    (old.score is distinct from new.score)
  ) then
    update achievements a
    set
      actual_value = new.actual_value,
      actual_date = new.actual_date,
      status = new.status,
      score = new.score,
      submitted_at = now()
    from goals g
    where a.goal_id = g.id
      and g.shared_parent_id = v_shared_parent
      and a.quarter = v_quarter
      and a.cycle_id = v_cycle_id
      and a.id != new.id;
  end if;
  return new;
end;
$$;

create trigger achievements_shared_sync_trigger
after update on achievements
for each row execute function sync_shared_achievements();

-- =====================================================
-- HELPER: Auto-create profile on signup
-- =====================================================
-- Role always starts as 'employee'. raw_user_meta_data is writable by the client
-- during signUp(), so trusting a "role" claim there would let anyone self-register
-- as admin. Promotion happens server-side via prevent_profile_privilege_escalation.
create or replace function handle_new_user()
returns trigger
language plpgsql
security definer
set search_path = public, pg_temp
as $$
begin
  insert into public.profiles (id, full_name, email, role)
  values (
    new.id,
    coalesce(new.raw_user_meta_data->>'full_name', split_part(new.email, '@', 1)),
    new.email,
    'employee'
  );
  return new;
end;
$$;

create trigger on_auth_user_created
  after insert on auth.users
  for each row execute function handle_new_user();

