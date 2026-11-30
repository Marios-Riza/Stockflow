# StockFlow frontend

React + TypeScript + Vite. With Spring Boot already running at localhost:8080:

```powershell
cd frontend
npm ci
npm run dev
```

Open http://localhost:5173. Run npm run build to type-check and create the production bundle.
Vite proxies /api to Spring Boot during local development; deployment must provide a same-origin API route over HTTPS.

Current scope: login, customer registration, logout, session expiry, authenticated role-specific navigation and current identity. The login session is stored in tab-scoped sessionStorage and verified against /auth/me on refresh. Logout and expiry clear it. Closing the tab normally ends the local session; browser session restore behavior varies. Browser JavaScript can read sessionStorage, so an HttpOnly cookie architecture with CSRF protection is a future production hardening task. The staff overview uses live inventory and order data. Products, categories, customers and suppliers have live management screens with create/edit, detail views, search, pagination, sorting and delete/deactivate operations. Product, customer and supplier search is server-side; categories use client-side filtering because the category API returns an array. Dashboard metrics use multiple API requests and are not an atomic financial report. No credentials are stored in source code. The committed package-lock.json is required for npm ci. When changing dependencies, update the lockfile and verify the build before committing.

Staff may archive and restore products from Products. Public catalog endpoints exclude archived products, and new orders reject them. Existing orders and stock quantities are preserved; dashboard product metrics cover active products only. Sales and purchase order creation, status actions and stock movement history are available in the staff workspace.

Customers can browse active products, maintain a browser-persisted cart while navigating, place unpaid orders and view/cancel eligible personal orders. Staff and customers can change passwords; customers can edit profile details. Administrators can create and enable/disable manager accounts. Movement actors show current account identity, not a historical snapshot of the person's name. Existing movements without actor IDs remain unidentified. Checkout does not process payments; cart quantities persist locally by account.

Reports are staff-only and use UTC dates: delivered sales by final status update, received purchases by receipt date, and order status breakdown by creation date. Inventory values are current selling-price snapshots. They are not profit or payment records. Product images are validated JPEG/PNG uploads stored in PostgreSQL (2 MB input, max 3000 px per side / 4 megapixels). Open a product's details as staff to upload or remove an image. Cart quantities now persist in browser localStorage by account ID; no credentials or prices are stored in the cart. This is local browser persistence, not a server-side cart.

The polished workspace uses grouped role-aware hash navigation (supports refresh, Back and Forward), a responsive sidebar, reusable SVG icons, dashboard skeletons and a native accessible confirmation dialog. No new packages are needed. Hash routes are UI state only; the backend remains responsible for authorization.

Final UI polish normalizes invalid role routes, returns to the top on page navigation, moves focus to the cart and opened details, shows catalog result counts, and uses a fallback for failed product images. The cart remains usable on smaller screens and long carts can scroll independently on desktop.
