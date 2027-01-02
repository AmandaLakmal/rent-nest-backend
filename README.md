# RentNest backend

The server side of RentNest, a rental management system for Sri Lanka. Built with Java 17, Spring Boot and MySQL. The pages are in `rent-nest-frontend`.

It does this work:

- Properties, units, public listings and enquiries
- Leases, deposits, and move-in and move-out records
- Monthly bills, late fees, shared electricity and water bills, payment slips and PayHere card payments
- Repairs with photos, and jobs for workers
- Invites by email or WhatsApp, reminders, reports and an audit log
- Optional AI help for repairs and for reading a lease

## How it is kept safe

| Goal | What is done |
|---|---|
| Confidentiality: only the right people see data | Each company's data is separate, and a record of another company answers 404. Passwords are stored with BCrypt. Uploaded files are private |
| Integrity: data is correct | The server calculates all money. CSRF protection is on. PayHere messages are checked by signature. Important changes are written in the audit log |
| Availability: it keeps working | Login, public forms, uploads, invites and AI have limits. If a new version does not answer, the old one comes back. The database and files are saved daily |

Found a security problem? Please tell the owner privately, and do not open a public issue.

## Run it on your computer

1. Open `database/create-local-databases.sql` in MySQL Workbench. Change the password in it, then run it as root.
2. Copy `local.properties.example` to `local.properties`, and write that password after `DB_PASSWORD=`. Git ignores `local.properties`, so your password stays on your computer.
3. From this folder:

```powershell
.\mvnw.cmd spring-boot:run
```

The tables are created automatically. In development, emails and their links are written to this window instead of being sent.

If port 8080 is in use, add `PORT=8081` to `local.properties`. If you change the port, start the frontend with the same one: `$env:BACKEND_URL = "http://localhost:8081"`.

## Online payment (optional)

Online payment stays hidden until both values are set. Get them from your PayHere sandbox account, under Integrations.

Write them in `local.properties`:

```properties
PAYHERE_MERCHANT_ID=your merchant ID
PAYHERE_MERCHANT_SECRET=your merchant secret
```

PayHere sends its answer to the live server, so a payment cannot be finished on `localhost`. Never put the secret in Git.

## AI help (optional)

The repair helper and the lease explainer stay hidden until a key is set. Get one at platform.claude.com. Every call costs a little money.

Write it in `local.properties`:

```properties
ANTHROPIC_API_KEY=your key
```

To try it for free on your own computer, get a Gemini key at aistudio.google.com/apikey and write this instead:

```properties
GEMINI_API_KEY=your key
```

Use free Gemini with dummy data only, because Google may keep and read free requests. The live server ignores this key. When both keys are set, Claude is used.

All users together can make 200 AI calls in one day, so the bill stays small. Change it with `AI_DAILY_LIMIT`.

Never put a key in Git.

## System owner (optional)

The system owner sees every company and can switch one off. Write an email that has no RentNest account yet, and a password of at least 12 characters, in `local.properties`. Then restart the backend:

```properties
SYSTEM_OWNER_EMAIL=your email
SYSTEM_OWNER_PASSWORD=your password
```

Log in on the normal login page. The account is created once. Remove `SYSTEM_OWNER_PASSWORD` after that, because changing it later does nothing. If you forget the password, use "Forgot your password?".

## Demo data (optional)

Write a password of at least 8 characters in `local.properties`, then restart the backend:

```properties
DEMO_PASSWORD=your demo password
```

This adds two demo companies with six months of bills, once. Every login uses this password:

| Email | Who |
|---|---|
| `admin@example.com` | Company admin. Keep this one private |
| `landlord@example.com` | Landlord |
| `manager@example.com` | Property manager |
| `tenant@example.com` | Tenant |
| `worker@example.com` | Worker |
| `admin2@example.com` | Admin of the second company, which cannot see the first |

Changing `DEMO_PASSWORD` later does not change the logins. The data gets old, so add it shortly before you show it. The live server never sends email to `@example.com`.

## Test

```powershell
.\mvnw.cmd test
```

Tests use only the `rentnest_test` database, and delete everything in it.

GitHub runs the same tests on every push to `development` and `main`.

## Live server

The live server is Ubuntu with Nginx, MySQL and systemd. Docker is not used. Everything it needs is in `deploy/`:

| File | Use |
|---|---|
| `rentnest.env.example` | All settings. Copy it to the server and fill it in there |
| `rentnest.service` | Starts RentNest and keeps it running |
| `nginx.conf`, `rentnest-proxy.conf` | HTTPS and request limits |
| `update-cloudflare-ips.sh` | Makes the list of Cloudflare addresses that Nginx trusts |
| `release.sh` | Starts a new version, and brings back the old one if it fails |
| `backup.sh` | Saves the database and files each day |

A push to `main` tests the code and builds one WAR file with the pages inside. It goes to the server only when the GitHub variable `DEPLOY_ENABLED` is `true`.

The live server uses environment variables, not `local.properties`. It refuses to start without `APP_DOMAIN`.
