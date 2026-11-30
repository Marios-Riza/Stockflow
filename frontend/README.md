# StockFlow frontend

React + TypeScript + Vite. With Spring Boot already running at localhost:8080:

```powershell
cd frontend
npm install
npm run dev
```

Open http://localhost:5173. Run npm run build to type-check and create the production bundle.
Vite proxies /api to Spring Boot during local development; deployment must provide a same-origin API route over HTTPS.

Current scope: login, customer registration, logout, session expiry, authenticated role-specific navigation and current identity. The token lives in memory only, so page refresh requires a new login. The remaining business screens are explicitly placeholders. No credentials are stored in source code. Commit the generated package-lock.json after verifying the installation.
