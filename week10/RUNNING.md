# Week 10 · Spring Boot deployment

This project is the Week 09 Spring API prepared for deployment in a Docker-capable host. It can run locally or connect to a managed MySQL service such as Railway MySQL; the same production profile can also point to RDS if AWS is chosen later.

## Local development

1. Keep a local MySQL database named `movie` with the Week 10 schema.
2. Copy `.env.example` values into the IDE run configuration and fill in `DB_PASSWORD` and a private `JWT_SECRET` (at least 32 bytes).
3. Run `./gradlew bootRun` from this directory with `SPRING_PROFILES_ACTIVE=local`.

The default profile is `local`. Both local and production profiles use `ddl-auto: validate`; the test-only `src/test/resources/application.yaml` continues to use H2 and `create-drop`.

## Deploy with Railway (recommended lower-cost route for this exercise)

Railway Free currently includes $1 of usage per month, one-click MySQL, and services that sleep when idle. A new account may receive a one-time $5 trial credit for 30 days. If the free usage is exhausted, services stop; Hobby has a $5 monthly minimum and may cost more if resource use exceeds the included amount. Check the live usage and plan in Railway before deploying. Trial database volumes have a limited retention period, so export any data you need before the trial ends.

1. Create a Railway project, add a MySQL service, then add a service from this GitHub repository and select branch `week10`.
2. Set the backend service root directory to `/week10`. Railway detects this directory's `Dockerfile`.
3. In the backend service's Variables tab, set these values. Replace `MySQL` in references if you used a different database service name.

   ```text
   SPRING_PROFILES_ACTIVE=prod
   DB_HOST=${{MySQL.MYSQLHOST}}
   DB_PORT=${{MySQL.MYSQLPORT}}
   DB_NAME=${{MySQL.MYSQLDATABASE}}
   DB_USER=${{MySQL.MYSQLUSER}}
   DB_PASSWORD=${{MySQL.MYSQLPASSWORD}}
   JWT_SECRET=<generate a private random value of at least 32 bytes>
   FRONTEND_ORIGIN=http://localhost:5173
   ```

   Leave `FRONTEND_ORIGIN` unset if the browser frontend is not being used yet. When one is deployed, set it to the frontend's exact origin (scheme, host, and optional port; no path). Multiple origins can be comma-separated.

4. Initialize the empty Railway database once. Install Railway CLI and the MySQL client, link the CLI to the project, then run from this directory:

   ```bash
   railway connect MySQL < 01_schema.sql
   ```

   The SQL uses `CREATE TABLE IF NOT EXISTS`; it does not drop databases or tables. The app itself will only validate the schema on startup.

5. Deploy the backend service. Railway provides a public HTTPS domain. Check `https://<generated-domain>/swagger-ui/index.html` and then run the API flow below from Postman. Requests over HTTP may be redirected to HTTPS.

## If using EC2 and RDS instead

Set `SPRING_PROFILES_ACTIVE=prod`, `DB_HOST` to the RDS endpoint, `DB_PORT=3306`, `DB_NAME=movie`, `DB_USER`, `DB_PASSWORD`, and `JWT_SECRET` in the EC2 service environment. Set `PORT=8080` and ensure EC2 binds publicly while RDS accepts MySQL only from the EC2 security group. The database user should have access only to the application database. Do not upload `.env`, passwords, JWT keys, or `.pem` files.

## API smoke check

Use the API base URL shown by the host. In order:

1. `POST /members` creates a disposable test account (201).
2. `POST /auth/login` returns an access token (200).
3. `GET /members/me` returns 401 without a token and 200 with `Authorization: Bearer <token>`.
4. `POST /ratings` creates a rating, then `GET /members/{memberId}/ratings` shows it; or `POST /favorites`, `GET /favorites/{movieId}`, and `GET /favorites` confirm a favorite.
5. Check an empty list and a duplicate request against the Week 09 expected response shape.

Keep credentials and access tokens out of screenshots. Record the API domain, `./gradlew test`/`./gradlew build` results, successful request/response screenshots, the platform's current usage view, and a plan to remove the service and database volume when finished.
