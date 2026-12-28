# RentNest backend

Java 17, Spring Boot and MySQL.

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

## Live server

Use environment variables, not `local.properties`. Set `SPRING_PROFILES_ACTIVE=prod`, `APP_DOMAIN`, `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, `MAIL_HOST`, `MAIL_USERNAME` and `MAIL_PASSWORD`. For online payment, also set `PAYHERE_MERCHANT_ID` and `PAYHERE_MERCHANT_SECRET`. For AI help, set `ANTHROPIC_API_KEY`. For real payments, set `PAYHERE_CHECKOUT_URL` to the live PayHere address. The application refuses to start without `APP_DOMAIN`.
