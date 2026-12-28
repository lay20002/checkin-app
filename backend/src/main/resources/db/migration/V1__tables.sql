-- Photos: leave attachments, ID cards and NSSF cards. In the old app these were in Google Drive.
CREATE TABLE photos (
  id           uuid PRIMARY KEY,
  content_type text NOT NULL,
  data         bytea NOT NULL,
  created_at   timestamptz NOT NULL DEFAULT now()
);

-- Google Sheet tab "Staff"
CREATE TABLE staff (
  seq               bigint GENERATED ALWAYS AS IDENTITY,   -- keeps the order in which people were added
  id                text PRIMARY KEY CHECK (id <> ''),
  name              text NOT NULL,
  email             text NOT NULL DEFAULT '',
  annual_leave_days numeric CHECK (annual_leave_days >= 0),  -- empty = the company default
  role              text NOT NULL DEFAULT '',
  phone             text NOT NULL DEFAULT '',
  probation_end     date,
  photo             text NOT NULL DEFAULT '',              -- small profile picture, as a data: address
  birthday          date,
  join_date         date,
  branch            text NOT NULL DEFAULT '',              -- project name, matches offices.name
  salary            numeric CHECK (salary >= 0),           -- USD a month
  dependents        integer CHECK (dependents >= 0),
  pin               text NOT NULL DEFAULT '',              -- Admin can read it, the same as in the old app
  gender            text NOT NULL DEFAULT '',
  marital           text NOT NULL DEFAULT '',
  dept              text NOT NULL DEFAULT '',
  id_card           text NOT NULL DEFAULT '',
  nssf_no           text NOT NULL DEFAULT '',
  active            boolean NOT NULL DEFAULT true,
  id_photo          uuid REFERENCES photos (id),
  nssf_photo        uuid REFERENCES photos (id),
  access            text NOT NULL DEFAULT 'STAFF' CHECK (access IN ('STAFF', 'MANAGER', 'HR', 'ADMIN')),
  day_off           smallint CHECK (day_off BETWEEN 1 AND 7)
);

-- Google Sheet tab "Offices"
CREATE TABLE offices (
  seq      bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
  name     text NOT NULL,
  lat      double precision NOT NULL,
  lng      double precision NOT NULL,
  radius_m double precision NOT NULL
);
CREATE UNIQUE INDEX offices_name ON offices (lower(name));

-- Google Sheet tab "Holidays"
CREATE TABLE holidays (
  holiday_date date PRIMARY KEY,
  name         text NOT NULL
);

-- Google Sheet tab "Log"
CREATE TABLE attendance (
  id         bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
  staff_id   text NOT NULL REFERENCES staff (id) ON UPDATE CASCADE,
  staff_name text NOT NULL,                 -- the name on that day
  work_date  date NOT NULL,
  type       text NOT NULL CHECK (type IN ('IN', 'OUT')),
  clock_time time(0) NOT NULL,
  status     text NOT NULL,                 -- the same Khmer text the app shows
  lat        double precision,
  lng        double precision,
  distance_m integer,
  edit_note  text NOT NULL DEFAULT '',      -- who corrected it, and when
  deleted    boolean NOT NULL DEFAULT false -- removed by HR, kept so the correction stays visible
);
-- One check-in and one check-out per person per day. The database guarantees this.
CREATE UNIQUE INDEX attendance_once ON attendance (staff_id, work_date, type) WHERE NOT deleted;
CREATE INDEX attendance_work_date ON attendance (work_date);

-- Google Sheet tab "Requests"
CREATE TABLE requests (
  seq          bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
  id           text NOT NULL UNIQUE,
  sent_at      timestamp(0) NOT NULL,
  staff_id     text NOT NULL REFERENCES staff (id) ON UPDATE CASCADE,
  staff_name   text NOT NULL,
  kind         text NOT NULL CHECK (kind IN ('LEAVE', 'LATE', 'MISSED_OUT', 'DAY_OFF')),
  leave_type   text CHECK (leave_type IN ('ANNUAL', 'HALF', 'SICK', 'MATERNITY', 'WEDDING', 'SPECIAL', 'UNPAID', 'PERSONAL', 'OTHER')),
  from_date    date NOT NULL,
  to_date      date NOT NULL,
  days         numeric(5, 1),               -- working days, for leave only
  half_day     text CHECK (half_day IN ('AM', 'PM')),
  clock_time   time(0),                     -- arrival time (LATE) or leaving time (MISSED_OUT)
  reason       text NOT NULL,
  status       text NOT NULL CHECK (status IN ('WAIT_MANAGER', 'WAIT_HR', 'APPROVED', 'REJECTED')),
  decided      text NOT NULL DEFAULT '',    -- when, who and note, as shown on the page
  manager_note text NOT NULL DEFAULT '',
  photo        uuid REFERENCES photos (id),
  CHECK (to_date >= from_date),
  CHECK ((kind = 'LEAVE') = (leave_type IS NOT NULL)),
  CHECK ((kind IN ('LATE', 'MISSED_OUT')) = (clock_time IS NOT NULL))
);
CREATE INDEX requests_staff ON requests (staff_id);

-- Google Sheet tab "Payroll". Money is kept exactly, never as a rounded computer number.
CREATE TABLE payroll (
  month       text NOT NULL CHECK (month ~ '^\d{4}-\d{2}$'),
  staff_id    text NOT NULL REFERENCES staff (id) ON UPDATE CASCADE,
  seq         bigint GENERATED ALWAYS AS IDENTITY,
  staff_name  text NOT NULL,
  role        text NOT NULL,
  salary      numeric NOT NULL,
  work_days   integer NOT NULL,
  absent      numeric NOT NULL,
  late_min    numeric NOT NULL,
  absent_ded  numeric NOT NULL,
  late_ded    numeric NOT NULL,
  allowance   numeric NOT NULL,
  bonus       numeric NOT NULL,
  th13        numeric NOT NULL,             -- 13th month salary
  gross       numeric NOT NULL,
  nssf        numeric NOT NULL,
  nssf_khr    numeric NOT NULL,
  dependents  integer NOT NULL,
  tax_base    numeric NOT NULL,
  tax_khr     numeric NOT NULL,
  tax         numeric NOT NULL,
  other       numeric NOT NULL,
  net         numeric NOT NULL,
  net_khr     numeric NOT NULL,
  rate        numeric NOT NULL CHECK (rate > 0),
  issued      boolean NOT NULL,             -- false = draft, true = staff can see the payslip
  note        text NOT NULL,
  updated_at  timestamp(0) NOT NULL,
  PRIMARY KEY (month, staff_id)
);

-- Admin accounts. In the old app these were in Script Properties.
CREATE TABLE admin_users (
  username      text PRIMARY KEY,
  name          text NOT NULL,
  password_hash text NOT NULL,              -- the password itself is never stored
  role          text NOT NULL CHECK (role IN ('owner', 'admin')),
  status        text NOT NULL CHECK (status IN ('active', 'pending', 'disabled')),
  must_change   boolean NOT NULL DEFAULT false,
  created_at    timestamp(0) NOT NULL,
  last_login    timestamp(0),
  staff_id      text UNIQUE REFERENCES staff (id) ON UPDATE CASCADE
);

-- Google Sheet tab "Admin Log"
CREATE TABLE audit_log (
  id     bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
  at     timestamp(0) NOT NULL,
  who    text NOT NULL,
  action text NOT NULL,
  detail text NOT NULL
);

-- Switches that Admin changes on the page
CREATE TABLE settings (
  key   text PRIMARY KEY,
  value text NOT NULL
);
