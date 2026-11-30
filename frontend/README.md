# StockFlow frontend

React + TypeScript + Vite. With Spring Boot already running at localhost:8080:

```powershell
cd frontend
npm install
npm run dev
```

Open http://localhost:5173. Run npm run build to type-check and create the production bundle.
Vite proxies /api to Spring Boot during local development; deployment must provide a same-origin API route over HTTPS.

Current scope: login, customer registration, logout, session expiry, authenticated role-specific navigation and current identity. The login session is stored in tab-scoped sessionStorage and verified against /auth/me on refresh. Logout and expiry clear it. Closing the tab normally ends the local session; browser session restore behavior varies. Browser JavaScript can read sessionStorage, so an HttpOnly cookie architecture with CSRF protection is a future production hardening task. The staff overview uses live inventory and order data; remaining business screens are explicitly placeholders. Dashboard metrics use multiple API requests and are not an atomic financial report. No credentials are stored in source code. Commit the generated package-lock.json after verifying the installation.
