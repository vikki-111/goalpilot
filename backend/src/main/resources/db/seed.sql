-- Demo seed for the Spring Boot backend (replaces supabase/seed.sql for API users).
-- Idempotent: safe to re-run. Demo account password hashes are BCrypt cost 10.
--
--   admin@demo.com    / Admin@123
--   manager1@demo.com / Manager@123
--   manager2@demo.com / Manager@123
--   emp1..emp4@demo.com / Employee@123

insert into app_users (id, email, password_hash) values
  ('aaaaaaaa-0000-0000-0000-000000000001', 'admin@demo.com',    '$2b$10$fUhcbk2zExEACMSpZwcjSekeGtGWXDTEmlurbCRHYTTpWb6Rvu7kS'),
  ('bbbbbbbb-0000-0000-0000-000000000001', 'manager1@demo.com', '$2b$10$XhA2os3DLxYBI9qaDkyEn.x15ntML7MmP1fbPSV9VInCLdB0xcYma'),
  ('bbbbbbbb-0000-0000-0000-000000000002', 'manager2@demo.com', '$2b$10$XhA2os3DLxYBI9qaDkyEn.x15ntML7MmP1fbPSV9VInCLdB0xcYma'),
  ('cccccccc-0000-0000-0000-000000000001', 'emp1@demo.com',     '$2b$10$UwdRTiPSRBlKZjZa1eNuIuUWgcNKqE118iANbotTof/2PlWs75T3O'),
  ('cccccccc-0000-0000-0000-000000000002', 'emp2@demo.com',     '$2b$10$UwdRTiPSRBlKZjZa1eNuIuUWgcNKqE118iANbotTof/2PlWs75T3O'),
  ('cccccccc-0000-0000-0000-000000000003', 'emp3@demo.com',     '$2b$10$UwdRTiPSRBlKZjZa1eNuIuUWgcNKqE118iANbotTof/2PlWs75T3O'),
  ('cccccccc-0000-0000-0000-000000000004', 'emp4@demo.com',     '$2b$10$UwdRTiPSRBlKZjZa1eNuIuUWgcNKqE118iANbotTof/2PlWs75T3O')
on conflict (email) do nothing;

insert into profiles (id, full_name, email, role, department, manager_id) values
  ('aaaaaaaa-0000-0000-0000-000000000001', 'Admin User',   'admin@demo.com',    'admin',    'Executive',   null),
  ('bbbbbbbb-0000-0000-0000-000000000001', 'Ravi Sharma',  'manager1@demo.com', 'manager',  'Engineering', null),
  ('bbbbbbbb-0000-0000-0000-000000000002', 'Priya Patel',  'manager2@demo.com', 'manager',  'Sales',       null),
  ('cccccccc-0000-0000-0000-000000000001', 'Ananya Singh', 'emp1@demo.com',     'employee', 'Engineering', 'bbbbbbbb-0000-0000-0000-000000000001'),
  ('cccccccc-0000-0000-0000-000000000002', 'Vikram Reddy', 'emp2@demo.com',     'employee', 'Engineering', 'bbbbbbbb-0000-0000-0000-000000000001'),
  ('cccccccc-0000-0000-0000-000000000003', 'Sneha Gupta',  'emp3@demo.com',     'employee', 'Sales',       'bbbbbbbb-0000-0000-0000-000000000002'),
  ('cccccccc-0000-0000-0000-000000000004', 'Arjun Nair',   'emp4@demo.com',     'employee', 'Sales',       'bbbbbbbb-0000-0000-0000-000000000002')
on conflict (id) do nothing;

insert into cycles (id, year, label, goal_setting_opens, q1_opens, q2_opens, q3_opens, q4_opens, is_active)
values ('dddddddd-0000-0000-0000-000000000001', 2026, 'FY 2026-27',
        '2026-03-01', '2026-05-01', '2026-08-01', '2026-11-01', '2027-02-01', true)
on conflict (id) do nothing;

insert into thrust_areas (name, cycle_id)
select t.name, 'dddddddd-0000-0000-0000-000000000001'
from (values ('Innovation'), ('Customer Focus'), ('Operational Excellence'),
             ('People & Culture'), ('Financial Performance')) as t(name)
where not exists (
  select 1 from thrust_areas x
  where x.name = t.name and x.cycle_id = 'dddddddd-0000-0000-0000-000000000001'
);

insert into goal_sheets (employee_id, cycle_id, status)
select p.id, 'dddddddd-0000-0000-0000-000000000001', 'draft'
from profiles p
where p.role = 'employee'
on conflict (employee_id, cycle_id) do nothing;

insert into escalation_rules (rule_type, threshold_days, is_active) values
  ('goal_not_submitted',    7,  true),
  ('goal_not_approved',     5,  true),
  ('checkin_not_completed', 10, true)
on conflict (rule_type) do nothing;
