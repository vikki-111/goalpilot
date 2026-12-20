-- GoalPilot schema (PostgreSQL), owned by the Spring Boot backend.
-- Replaces supabase/schema.sql. Authorization is enforced in the service layer
-- (see SecurityService); the database enforces integrity via constraints/triggers.

create extension if not exists pgcrypto;

create type user_role as enum ('employee', 'manager', 'admin');
create type uom_type as enum ('min', 'max', 'timeline', 'zero');
create type goal_status as enum ('draft', 'submitted', 'approved', 'returned', 'locked');
create type checkin_status as enum ('not_started', 'on_track', 'completed');
create type quarter as enum ('Q1', 'Q2', 'Q3', 'Q4');

-- USERS (replaces Supabase auth.users; BCrypt password hashes)
create table app_users (
  id uuid primary key default gen_random_uuid(),
  email text not null unique,
  password_hash text not null,
  created_at timestamptz not null default now()
);

create table profiles (
  id uuid primary key references app_users(id) on delete cascade,
  full_name text not null,
  email text not null unique,
  role user_role not null default 'employee',
  department text,
  manager_id uuid references profiles(id),
  created_at timestamptz default now()
);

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

create table thrust_areas (
  id uuid primary key default gen_random_uuid(),
  name text not null,
  cycle_id uuid references cycles(id) on delete cascade,
  created_at timestamptz default now()
);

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

create table goals (
  id uuid primary key default gen_random_uuid(),
  sheet_id uuid references goal_sheets(id) on delete cascade,
  thrust_area_id uuid references thrust_areas(id),
  title text not null,
  description text,
  uom_type uom_type not null,
  target_value numeric,
  target_date date,
  weightage numeric not null check (weightage >= 0 and weightage <= 100),
  is_shared boolean default false,
  shared_parent_id uuid references goals(id),
  is_readonly_title boolean default false,
  sort_order int default 0,
  created_at timestamptz default now()
);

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

create table checkin_comments (
  id uuid primary key default gen_random_uuid(),
  achievement_id uuid references achievements(id) on delete cascade,
  manager_id uuid references profiles(id),
  comment text not null,
  created_at timestamptz default now()
);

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

create table escalation_rules (
  id uuid primary key default gen_random_uuid(),
  rule_type text not null check (rule_type in (
    'goal_not_submitted', 'goal_not_approved', 'checkin_not_completed'
  )),
  threshold_days int not null check (threshold_days > 0),
  is_active boolean not null default true,
  created_at timestamptz default now(),
  unique (rule_type)
);

create table escalation_log (
  id uuid primary key default gen_random_uuid(),
  rule_type text not null check (rule_type in (
    'goal_not_submitted', 'goal_not_approved', 'checkin_not_completed'
  )),
  employee_id uuid not null references profiles(id) on delete cascade,
  manager_id uuid references profiles(id) on delete set null,
  cycle_id uuid not null references cycles(id) on delete cascade,
  quarter quarter,
  escalation_level int not null default 1 check (escalation_level between 1 and 3),
  resolved boolean not null default false,
  created_at timestamptz default now()
);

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
-- One live row per (rule, employee, cycle, quarter). A generated key cannot express the
-- nullable-quarter case (enum-to-text casts are not immutable), so use two indexes:
create unique index escalation_log_key_quarter on escalation_log(rule_type, employee_id, cycle_id, quarter)
  where quarter is not null;
create unique index escalation_log_key_no_quarter on escalation_log(rule_type, employee_id, cycle_id)
  where quarter is null;
