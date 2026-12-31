# SnapNResolve server

The server for **SnapNResolve**, an AI-prioritised campus issue tracker (BCA644 final-year project).
Students report problems with a photo; the AI picks the department and urgency and spots duplicates;
the admin assigns a technician; the technician fixes it and uploads a proof photo; the admin approves.

| Part | Technology |
|---|---|
| Server | Java 17+, Spring Boot 4, Spring Security (JWT login tokens) |
| Database | PostgreSQL on Neon (`database/schema.sql`) |
| Photos | Cloudinary |
| AI | Python, scikit-learn, Flask (`ai-service/`) |
| Online | Render (`render.yaml`, `Dockerfile`) |

## Complaint life

```
Reported --admin assigns--> Assigned --technician starts--> In Progress
   --technician sends proof photo--> Under Review --admin approves--> Resolved
                                    Under Review --admin sends back--> In Progress
```
Priority = urgency score (0–100) + 5 for every upvote.

## Links (API)

All links except health, signup and login need the header `Authorization: Bearer <token>`.
Errors always look like `{ "status": 400, "message": "..." }`.

| Who | Method and link | What it does |
|---|---|---|
| everyone | `GET /api/health` | is the server up? |
| everyone | `POST /api/auth/signup` | `{full_name, email, password}` → `{token, user}` |
| everyone | `POST /api/auth/login` | `{email, password}` → `{token, user}` |
| logged in | `GET /api/auth/me` | who am I |
| logged in | `POST /api/photos` | form-data `file` (+ `kind` = complaint/proof) → `{url, public_id}` |
| logged in | `POST /api/complaints/analyze` | AI check before saving: department, urgency, reasons, duplicate |
| logged in | `POST /api/complaints` | report: JSON `{description, building, spot, latitude, longitude, photo_url, force}` or form-data with `photo`. 409 + `duplicate_id` if the same problem is open |
| logged in | `GET /api/complaints` | all complaints; filters `status, category, urgency, building, search, sort=priority/upvotes/newest, open_only` |
| logged in | `GET /api/complaints/mine` | complaints I reported |
| logged in | `GET /api/complaints/{id}` | one complaint + `history` |
| logged in | `POST /api/complaints/{id}/upvote` | upvote / remove my upvote → `{upvoted, upvote_count}` |
| admin | `PATCH /api/admin/complaints/{id}` | `{status, technician_id, category, admin_note}` (any of them) |
| admin | `POST /api/admin/complaints/{id}/approve` | `{note?}` Under Review → Resolved |
| admin | `POST /api/admin/complaints/{id}/reject` | `{note}` Under Review → In Progress |
| admin | `POST /api/admin/complaints/{id}/proof` | form-data `photo`: admin uploads a proof photo |
| admin | `GET /api/technicians` | technicians with their open jobs |
| admin | `POST /api/admin/technicians` | `{name, email, password, department, phone}` (makes a technician login) |
| admin | `PATCH /api/admin/technicians/{id}` | `{is_active: false}` switch off / on |
| admin | `GET /api/admin/analytics` | numbers for the charts |
| technician | `GET /api/technician/complaints` | my jobs |
| technician | `POST /api/technician/complaints/{id}/start` | Assigned → In Progress |
| technician | `POST /api/technician/complaints/{id}/finish` | `{proof_photo_url, note}` or form-data `photo`, `note` → Under Review |

## Run it on your laptop

1. Copy `.env.example` to `.env` and fill in the values (never commit `.env`).
2. Start the AI (optional; without it the server uses keyword rules):
   `cd ai-service`, `pip install -r requirements.txt`, `python app.py`
3. Start the server: `.\mvnw.cmd spring-boot:run` (Windows) and open http://localhost:8081/api/health

## Code map

| Folder (`src/main/java/com/snapnresolve/server`) | What is in it |
|---|---|
| `auth` | signup, login, tokens |
| `user` | the users table |
| `photo` | saving photos on Cloudinary |
| `complaint` | complaints, upvotes, history, the status rules (`WorkflowService`) |
| `ai` | calling the Python AI, keyword backup rules |
| `technician` | technicians (admin list) and the technician's own job links |
| `admin` | admin complaint actions and analytics |
| `config` | security rules and error messages |
