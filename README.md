# Exam Portal

This repository contains an Angular frontend (`examfront`) and a Spring Boot API (`examServer`).

## Deployment overview

- Frontend: GitHub Pages, deployed by `.github/workflows/deploy-github-pages.yml` on pushes to `main`.
- Backend: Render, configured by `render.yaml`.
- Database: MySQL hosted by Filess.io.
- Profile pictures: local backend storage for the initial deployment; Google Drive OAuth can be configured later.

No credentials are stored in the repository. Configure them in the hosting service dashboards described below.

## GitHub Pages frontend

1. In the repository's **Settings > Secrets and variables > Actions > Variables**, add:
   - `API_BASE_URL`: the HTTPS base URL for the deployed Render service, for example `https://your-service.onrender.com` (no trailing slash).
2. In **Settings > Pages**, choose **GitHub Actions** as the build and deployment source.
3. Push to `main` or run **Deploy Angular app to GitHub Pages** from the Actions tab.

The workflow builds the Angular app with the repository subpath as its base URL and publishes a `404.html` fallback for Angular routes. For a custom Pages domain, adjust `CORS_ALLOWED_ORIGINS` on Render to that domain's origin.

For local development, `npm start` uses `http://localhost:5151`. A production build outside the workflow uses the placeholder in `examfront/src/environments/environment.prod.ts`; replace it with the Render API URL or run the workflow, which injects the `API_BASE_URL` Actions variable.

## Render backend and Filess.io MySQL

1. Create a Filess.io MySQL database and enable connections from the Render service. Record the host, port, database name, username, and password.
2. In Render, create a **Blueprint** from this repository and use `render.yaml`. Set the following environment variables in the Render service's **Environment** settings:
   - `SPRING_DATASOURCE_URL`: JDBC URL supplied from the Filess.io connection details, in the form `jdbc:mysql://HOST:PORT/DATABASE` (add any connection parameters required by Filess.io).
   - `SPRING_DATASOURCE_USERNAME`: Filess.io database username.
   - `SPRING_DATASOURCE_PASSWORD`: Filess.io database password.
   - `CORS_ALLOWED_ORIGINS`: comma-separated allowed browser origins; the Blueprint defaults to `https://codewithmithun6.github.io`.
3. If using a custom Render service name, set `API_BASE_URL` in the GitHub Actions variables to the corresponding `https://...onrender.com` URL.

Render supplies `PORT` automatically. The application uses it as its HTTP port. `MAIL_USERNAME` and `MAIL_APP_PASSWORD` can be set in Render if email/OTP delivery is required; set `MAIL_HOST` and `MAIL_PORT` only when using a non-Gmail SMTP server.

The default Hibernate setting updates the database schema automatically (`spring.jpa.hibernate.ddl-auto=update`). Ensure the database is reachable from Render before deploying.

The initial Blueprint uses local profile-picture storage and needs no Google credentials. Render's local filesystem is ephemeral, so uploaded profile pictures may disappear after a restart or redeploy. Configure Google Drive storage later if persistent picture storage is required.

## Google Drive profile-picture storage

This is an optional follow-up after the initial deployment. Do not set these variables until the Google OAuth setup is complete.

The backend uses OAuth to access the personal Google Drive account that authorizes it. It creates an `Exam Portal profile pictures` folder in that account on first upload.

1. In Google Cloud, enable the Google Drive API and configure the OAuth consent screen for your Google account.
2. Create a Web application OAuth client and add `https://developers.google.com/oauthplayground` as an authorized redirect URI.
3. In OAuth 2.0 Playground, configure it to use your client ID and secret, authorize the scope `https://www.googleapis.com/auth/drive.file` as the account that should own the images, then exchange the code for tokens. Save the refresh token privately.
4. In the Render service's **Environment** settings, configure:
   - `PROFILE_PICTURE_STORAGE=google-drive`
   - `GOOGLE_OAUTH_CLIENT_ID`
   - `GOOGLE_OAUTH_CLIENT_SECRET`
   - `GOOGLE_OAUTH_REFRESH_TOKEN`
5. The backend sets uploaded images to **Anyone with the link - Viewer** so browser profile images can load without exposing OAuth credentials. Treat profile photos as publicly viewable.

Keep the OAuth client credentials and refresh token out of Git and chat. If the OAuth consent screen remains in Testing mode, Google may expire refresh tokens after seven days. Local development defaults to disk storage under `examServer/uploads`; no cloud credentials are needed locally.

## Local builds

From `examfront`, run `npm ci` and `npm run build`.

From `examServer`, run `./mvnw clean package` (Windows: `mvnw.cmd clean package`).
