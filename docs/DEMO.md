# Portfolio demo data

This optional script is **not a Flyway migration** and is never executed by application startup. Use it only on a demonstration database. On Windows, from the repository root with the Docker stack running:

```powershell
powershell -ExecutionPolicy Bypass -File .\scripts\seed-demo.ps1
```

The wrapper uses docker compose exec against the db service, not the native PostgreSQL server. No existing records are removed or overwritten. Categories with matching names are reused. It creates 40 fictional technology products, 6 categories (new or reused), 8 suppliers, 15 customer records, 60 sales orders and 18 purchase orders over the past four weeks. Inventory quantities and movements balance, order item prices and totals are snapshots, and pending/cancelled orders follow the application's inventory semantics. Synthetic historical stock movements have no actor; the interface identifies them as historical/system records.

The SQL is a single transaction with an advisory lock and a persistent seed marker. Re-running it is a no-op after success; an error rolls everything back. Do not remove the seed marker or run this against actual business data. This script directly inserts synthetic history because public API timestamps are generated at the present time. Existing Docker administrator credentials remain unchanged. The separate enrichment script below adds original PNG illustrations and two login accounts.

Open http://localhost:8088 and explore Overview, Products, Sales orders, Purchase orders, Stock movements, and Reports (last 30 days). For screenshots, use only fictional records and never include the .env file, passwords, or JWTs.

## Add catalog artwork and demo logins

With Java 21 available locally and the Docker stack running, execute:

```powershell
powershell -ExecutionPolicy Bypass -File .\scripts\enrich-demo.ps1
```

This renders original, stylized product illustrations with Java AWT and uploads them via the existing authenticated product image API. They are illustrative artwork, not photographs of real products. It only fills missing images on the 40 seeded active products; existing uploads are preserved. No external image service or schema change is required. The script creates a manager and a separate customer login with randomly generated passwords in the ignored local .env.demo-accounts file; reruns verify existing credentials rather than resetting them. The 15 historical customer records remain unchanged and the new demo shopper starts without order history. Keep these credentials private. Do not run this script on a public or real business database.
