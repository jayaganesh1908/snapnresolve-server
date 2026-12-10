-- SnapNResolve database: 5 tables
-- Run this whole file on Neon. "if not exists" makes it safe to run again.

-- 1. USERS: everyone who can log in (students, admins, technicians)
create table if not exists users (
  id            bigint generated always as identity primary key,
  full_name     text not null,
  email         text not null unique,
  password_hash text not null,
  role          text not null default 'user'
                check (role in ('user', 'admin', 'technician')),
  created_at    timestamptz not null default now()
);

-- 2. TECHNICIANS: extra details for users whose role is 'technician'
create table if not exists technicians (
  id          bigint generated always as identity primary key,
  user_id     bigint not null unique references users(id) on delete cascade,
  department  text not null
              check (department in ('Electrical', 'Plumbing', 'IT Hardware', 'Sanitation', 'Maintenance')),
  phone       text,
  is_active   boolean not null default true,
  created_at  timestamptz not null default now()
);

-- 3. COMPLAINTS: every problem a student reports
create table if not exists complaints (
  id                  bigint generated always as identity primary key,
  reporter_id         bigint not null references users(id),

  -- what the student sends
  description         text not null,
  building            text not null,
  spot                text,
  latitude            double precision,
  longitude           double precision,
  photo_url           text,

  -- what the AI decides
  category            text not null
                      check (category in ('Electrical', 'Plumbing', 'IT Hardware', 'Sanitation', 'Maintenance')),
  category_confidence real not null default 0
                      check (category_confidence between 0 and 1),
  urgency             text not null check (urgency in ('High', 'Medium', 'Low')),
  urgency_score       integer not null check (urgency_score between 0 and 100),
  ai_reasons          text[] not null default '{}',
  ai_source           text not null default 'keyword' check (ai_source in ('ml', 'keyword')),
  duplicate_of        bigint references complaints(id),

  -- the work
  status              text not null default 'Reported'
                      check (status in ('Reported', 'Assigned', 'In Progress', 'Under Review', 'Resolved')),
  technician_id       bigint references technicians(id),
  proof_photo_url     text,
  proof_note          text,
  admin_note          text,

  -- priority = urgency score + 5 points per upvote (worked out by the database)
  upvote_count        integer not null default 0 check (upvote_count >= 0),
  priority_score      integer generated always as (urgency_score + 5 * upvote_count) stored,

  -- dates
  created_at          timestamptz not null default now(),
  assigned_at         timestamptz,
  resolved_at         timestamptz,

  -- rules
  constraint technician_needed
    check (status = 'Reported' or technician_id is not null),
  constraint proof_needed
    check (status not in ('Under Review', 'Resolved') or proof_photo_url is not null)
);

-- 4. UPVOTES: who upvoted which complaint (one upvote per person per complaint)
create table if not exists upvotes (
  complaint_id  bigint not null references complaints(id) on delete cascade,
  user_id       bigint not null references users(id) on delete cascade,
  created_at    timestamptz not null default now(),
  primary key (complaint_id, user_id)
);

-- 5. STATUS_HISTORY: every status change, for the tracker on the complaint page
create table if not exists status_history (
  id            bigint generated always as identity primary key,
  complaint_id  bigint not null references complaints(id) on delete cascade,
  status        text not null
                check (status in ('Reported', 'Assigned', 'In Progress', 'Under Review', 'Resolved')),
  note          text,
  changed_by    bigint references users(id),
  created_at    timestamptz not null default now()
);

-- Indexes: make common searches fast
create index if not exists complaints_status_idx      on complaints (status);
create index if not exists complaints_duplicate_idx   on complaints (building, category, created_at);
create index if not exists complaints_reporter_idx    on complaints (reporter_id);
create index if not exists complaints_technician_idx  on complaints (technician_id);
create index if not exists status_history_complaint_idx on status_history (complaint_id);