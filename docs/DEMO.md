# Portfolio demo data

This optional script is **not a Flyway migration** and is never executed by application startup. Use it only on a demonstration database. On Windows, from the repository root with the Docker stack running:

```powershell
powershell -ExecutionPolicy Bypass -File .\scripts\seed-demo.ps1
```

The wrapper uses docker compose exec against the db service, not the native PostgreSQL server. No existing records are removed or overwritten. Categories with matching names are reused. It creates 40 fictional technology products, 6 categories (new or reused), 8 suppliers, 15 customer records, 60 sales orders and 18 purchase orders over the past four weeks. Inventory quantities and movements balance, order item prices and totals are snapshots, and pending/cancelled orders follow the application's inventory semantics. Synthetic historical stock movements have no actor; the interface identifies them as historical/system records.

The SQL is a single transaction with an advisory lock and a persistent seed marker. Re-running it is a no-op after success; an error rolls everything back. Do not remove the seed marker or run this against actual business data. This script directly inserts synthetic history because public API timestamps are generated at the present time. It does not create login accounts or upload product images. Existing Docker administrator credentials remain unchanged. Register a separate fictional customer through the storefront to demonstrate checkout. Product cards use the existing initials placeholder until images are uploaded.

Open http://localhost:8088 and explore Overview, Products, Sales orders, Purchase orders, Stock movements, and Reports (last 30 days). For screenshots, use only fictional records and never include the .env file, passwords, or JWTs.
