# BM Attendance: Vue.js, Java Spring Boot and PostgreSQL

The Staff page and the Admin page, with every screen saving to a real database.
All people in this project are invented. It does not touch your live app or your Google Sheet.

## Run it on your computer

1. Install **Docker Desktop** from https://www.docker.com/products/docker-desktop/ and open it.
2. If an earlier example is still running, stop it first (`Ctrl + C`). This one needs ports 8080 and 8081.
3. Unzip this folder. Open a terminal (Windows: PowerShell) inside the folder that has `docker-compose.yml`.
4. Type this and press Enter. The first time takes several minutes.

       docker compose up --build

5. Open the page you want. Each one has its own URL:

   | Page | URL |
   |---|---|
   | Staff | http://localhost:8080 |
   | Admin | http://localhost:8081 |

To stop, press `Ctrl + C`. Your data stays for next time.

| Page | Sign in with |
|---|---|
| Staff | `S001`, PIN `1234` |
| Sales staff (can ask for a day off) | `S002`, PIN `1234` |
| Manager | `S009` (Accounting) or `S005` (Sales), PIN `1234` |
| HR | `S003`, PIN `1234` |
| Admin | `admin`, password `sample1`. It asks you to choose a new password |

Refreshing the page keeps you signed in. Closing the tab signs you out. The PIN and password are never kept in the page.

To add an Admin, sign in as the main Admin and open **ការកំណត់**, then **បង្កើតគណនីថ្មី**. Nobody can register from the sign-in page.

### Test Check-in when you are not at the office

Check-in uses your real location, so make your own place the office first:

1. Sign in to Admin. Open **ការកំណត់**, then **គម្រោង**, and tap the pencil next to MK5.
2. Tap **យកទីតាំងខ្ញុំឥឡូវ**, choose Allow, then **រក្សាទុកគម្រោង**.
3. On the Staff page, sign in as `S001`, tap Check-in and choose Allow.

## Try the whole path

1. Staff `S001`: Check-in, then ask for leave.
2. Manager `S009`: approve it.
3. HR `S003`: approve it.
4. Admin: see it under Requests and Attendance.
5. Admin: Payroll, type an allowance, then issue the payslips.
6. Staff `S001`: open Payslip.

## Start empty, with your own staff

This deletes everything in this test database. It does not touch your Google Sheet.

1. Type `docker compose down -v`
2. In `docker-compose.yml`, delete the lines `SPRING_PROFILES_ACTIVE` and `ADMIN_FIRST_PASSWORD`.
3. Type `docker compose up --build`
4. Find the line `First Admin account: username admin, password ...` in the terminal. Sign in with it.
5. Add your office under Settings, then your staff.

After this, never type `down -v` again. It deletes your data.

## Backup

On your own computer there is no automatic backup. With the app running, type:

    docker compose exec db pg_dump -U checkin -Fc -f /tmp/backup.dump checkin
    docker compose cp db:/tmp/backup.dump backup.dump

The file `backup.dump` holds salaries, PINs and photos. Keep it private.

## The main Admin forgot the password

1. In `docker-compose.yml`, under `DB_URL`, add `ADMIN_RESET_PASSWORD: a-new-password`
2. Type `docker compose up --build` and sign in as `admin`.
3. Delete that line again.

## Same as the live app

The rules come from Code.gs. The old code and the new code were given the same random work 12,675 times, payroll included, and gave the same answers.
These are the live app's rules too, so you may want to decide on them:

- Annual leave can be asked for beyond what is left. The approver sees the balance.
- The same dates can be asked for twice.
- People marked Inactive are still in the payroll list with their salary.
- `Sale` and `Sales` count as two departments. A Manager of one does not see the other.
- Admins can read the staff PINs.

## Different from the live app

- Changing a Staff ID also moves that person's attendance, requests and payslips to the new ID.
- History shows the last 14 dates in date order. Payslips show the newest 12 months.
- Photos are kept in the database, not in Google Drive. A photo link works for 6 hours.
- Restarting the server signs everyone out.
- Not included: Google Sheet and Drive buttons, "Remember me on this phone", the home screen shortcut, and copying your real data from the Google Sheet.

## Put it online

Do not put this copy online. It has sample staff, and passwords that everybody can read here.
Use the separate production package. It sets up a server with HTTPS, two addresses and a nightly backup.

Before your staff use it for real, copy the real data in. Then compare one full month of attendance and payroll with the live app.

## Change the design or the text

You need Node.js 22 or newer.

    cd frontend
    npm install
    npm run dev

Keep Docker running, then open http://localhost:5173 (Staff) or http://localhost:5173/admin.html (Admin).
To work without Java, set `VITE_BACKEND=sample` in `frontend/.env`. Set it back to `java` before you build.

| Folder | What is inside |
|---|---|
| `frontend/src/staff`, `frontend/src/admin` | One file for each screen in `views` |
| `frontend/src/shared/api.js` | Every call from the pages to Java |
| `backend/src/main/java` | The rules. `PayCalculator` is payroll, `StatusRule` is late or early |
| `backend/src/main/resources/application.yml` | Work hours, distances and payroll switches (CONFIG in Code.gs) |
| `backend/src/main/resources/db/migration` | The database tables |
| `backend/src/test` | 609 checks. 600 of them are payroll answers from Code.gs |
# checkin-app
# checkin-app
# checkin-app
