# RentNest backend

Java 17, Spring Boot and MySQL.

## Run it on your computer

1. Open `database/create-local-databases.sql` in MySQL Workbench. Change the password in it, then run it as root.
2. In PowerShell, from this folder:

```powershell
$env:DB_PASSWORD = "the password you chose"
$env:PORT = "8081"          # only if port 8080 is in use
.\mvnw.cmd spring-boot:run
```

The tables are created automatically. In development, emails and their links are written to this window instead of being sent.

If you change the port, start the frontend with the same one: `$env:BACKEND_URL = "http://localhost:8081"`.

## Online payment (optional)

Online payment stays hidden until both values are set. Get them from your PayHere sandbox account, under Integrations.

```powershell
$env:PAYHERE_MERCHANT_ID = "your merchant ID"
$env:PAYHERE_MERCHANT_SECRET = "your merchant secret"
```

PayHere sends its answer to the live server, so a payment cannot be finished on `localhost`. Never put the secret in Git.

## AI help (optional)

The repair helper and the lease explainer stay hidden until a key is set. Get one at platform.claude.com. Every call costs a little money.

```powershell
$env:ANTHROPIC_API_KEY = "your key"
$env:ANTHROPIC_MODEL = "claude-opus-5-6"   # only to use another model
```

Never put the key in Git.

## Test

```powershell
$env:DB_PASSWORD = "the password you chose"
.\mvnw.cmd test
```

Tests use only the `rentnest_test` database, and delete everything in it.

## Live server

Set `SPRING_PROFILES_ACTIVE=prod`, `APP_DOMAIN`, `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, `MAIL_HOST`, `MAIL_USERNAME` and `MAIL_PASSWORD`. For online payment, also set `PAYHERE_MERCHANT_ID` and `PAYHERE_MERCHANT_SECRET`. For AI help, set `ANTHROPIC_API_KEY`. For real payments, set `PAYHERE_CHECKOUT_URL` to the live PayHere address. The application refuses to start without `APP_DOMAIN`.
