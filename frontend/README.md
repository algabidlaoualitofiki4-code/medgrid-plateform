# MedGrid Frontend (React + JavaScript + Nginx)

The frontend is written entirely in `.js` and `.jsx`:

- `src/models/` contains role and RFC 7807 problem models.
- `src/views/` contains the login, protected routes, app shell and problem alert.
- `src/controllers/` contains authentication state and the HTTP client, including bearer
  tokens, correlation IDs and automatic refresh after `401`.
- `src/App.jsx` defines the application routes; `src/main.jsx` mounts the React application.

Build locally with `npm ci && npm run build`. The Nginx container serves the SPA and proxies
`/api/` requests to the MedGrid gateway.
