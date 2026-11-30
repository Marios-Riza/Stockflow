-- Optional, fictional portfolio dataset. Run ONLY against a demo database.
-- A single transaction ensures a failed run leaves no partial dataset.
BEGIN;
SELECT pg_advisory_xact_lock(830241901);
CREATE TABLE IF NOT EXISTS stockflow_demo_seed_runs (
    seed_name VARCHAR(80) PRIMARY KEY,
    applied_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

DO $seed$
DECLARE
    anchor TIMESTAMPTZ := CURRENT_TIMESTAMP - INTERVAL '6 hours';
    started TIMESTAMPTZ := CURRENT_TIMESTAMP - INTERVAL '35 days';
    cat_id BIGINT;
    p_id BIGINT;
    customer_ids BIGINT[] := ARRAY[]::BIGINT[];
    supplier_ids BIGINT[] := ARRAY[]::BIGINT[];
    product_ids BIGINT[] := ARRAY[]::BIGINT[];
    rec RECORD;
    p RECORD;
    names TEXT[] := ARRAY['Alex Morgan','Jamie Brooks','Taylor Reed','Jordan Ellis','Casey Parker','Sam Rivera','Robin Hayes','Avery Quinn','Drew Bennett','Riley Stone','Morgan Lane','Cameron Blake','Skyler Wells','Finley Carter','Rowan Mills'];
    companies TEXT[] := ARRAY['Northstar Components','BluePeak Distribution','Vertex Office Supply','Clearline Displays','Atlas Networking','Vault Storage Wholesale','Oakfield Electronics','Brightpath Accessories'];
    day_no INTEGER;
    slot_no INTEGER;
    line_no INTEGER;
    n INTEGER;
    idx INTEGER;
    first_idx INTEGER;
    second_idx INTEGER;
    qty INTEGER;
    initial_qty INTEGER;
    order_id BIGINT;
    order_state TEXT;
    event_at TIMESTAMPTZ;
    created TIMESTAMPTZ;
    unit_cost NUMERIC(12,2);
    order_total NUMERIC(24,2);
BEGIN
    IF current_database() <> 'stockflow' THEN
        RAISE EXCEPTION 'This seed expects the StockFlow demo database named stockflow';
    END IF;
    IF EXISTS (SELECT 1 FROM stockflow_demo_seed_runs WHERE seed_name = 'portfolio-v1') THEN
        RAISE NOTICE 'Portfolio demo data already installed; no changes made.';
        RETURN;
    END IF;
    IF EXISTS (SELECT 1 FROM products WHERE sku LIKE 'DEMO-%')
       OR EXISTS (SELECT 1 FROM customers WHERE email LIKE 'demo-customer-%@example.test')
       OR EXISTS (SELECT 1 FROM suppliers WHERE email LIKE 'demo-supplier-%@example.test') THEN
        RAISE EXCEPTION 'Existing demo identifiers detected without seed marker; refusing to overwrite records.';
    END IF;

    -- Reuse matching category names, never overwrite existing categories.
    INSERT INTO categories(name)
    VALUES ('Computers'),('Displays'),('Peripherals'),('Networking'),('Storage'),('Accessories')
    ON CONFLICT (LOWER(name)) DO NOTHING;

    FOR n IN 1..15 LOOP
        INSERT INTO customers(first_name,last_name,email,active,created_at,updated_at)
        VALUES (split_part(names[n],' ',1),split_part(names[n],' ',2),
                'demo-customer-' || n || '@example.test',TRUE,started,started)
        RETURNING id INTO p_id;
        customer_ids := array_append(customer_ids,p_id);
    END LOOP;

    FOR n IN 1..8 LOOP
        INSERT INTO suppliers(company_name,contact_person,email,active,created_at,updated_at)
        VALUES (companies[n],'Demo contact ' || n,'demo-supplier-' || n || '@example.test',TRUE,started,started)
        RETURNING id INTO p_id;
        supplier_ids := array_append(supplier_ids,p_id);
    END LOOP;

    -- Last six products are deliberate low-stock / out-of-stock examples.
    FOR rec IN SELECT * FROM (VALUES
        (1, 'DEMO-001', 'Computers', 'AeroBook 14 Laptop', 749.90, '14-inch everyday laptop with 16 GB RAM and a 512 GB SSD.'),
        (2, 'DEMO-002', 'Computers', 'StudioBook 16 Laptop', 1199.00, '16-inch workstation laptop with 32 GB RAM and a 1 TB SSD.'),
        (3, 'DEMO-003', 'Computers', 'MiniCore Desktop', 529.00, 'Compact desktop computer for office and home work.'),
        (4, 'DEMO-004', 'Computers', 'Vertex Gaming PC', 1399.00, 'Desktop gaming system with dedicated graphics and a 1 TB SSD.'),
        (5, 'DEMO-005', 'Computers', 'Workstation Pro Desktop', 999.00, 'Business desktop with 32 GB memory and dual display support.'),
        (6, 'DEMO-006', 'Computers', 'FlexBook 13 Laptop', 899.00, 'Lightweight convertible laptop with a touchscreen.'),
        (7, 'DEMO-007', 'Computers', 'OfficeBook 15 Laptop', 599.00, '15-inch laptop designed for everyday productivity.'),
        (8, 'DEMO-008', 'Displays', 'ClearView 24 Monitor', 129.90, '24-inch Full HD IPS monitor with HDMI input.'),
        (9, 'DEMO-009', 'Displays', 'ClearView 27 QHD Monitor', 249.90, '27-inch 1440p display with adjustable stand.'),
        (10, 'DEMO-010', 'Displays', 'UltraWide 34 Monitor', 429.00, '34-inch ultrawide curved display for multitasking.'),
        (11, 'DEMO-011', 'Displays', 'PixelPro 32 4K Monitor', 399.00, '32-inch 4K display with USB-C connectivity.'),
        (12, 'DEMO-012', 'Displays', 'TravelView 15 Portable Monitor', 169.90, 'Portable USB-C powered secondary display.'),
        (13, 'DEMO-013', 'Displays', 'SwiftView 27 Gaming Monitor', 279.90, '27-inch high-refresh-rate gaming display.'),
        (14, 'DEMO-014', 'Peripherals', 'TypeCraft Mechanical Keyboard', 69.90, 'Mechanical keyboard with tactile switches and wired USB.'),
        (15, 'DEMO-015', 'Peripherals', 'ClickPro Wireless Mouse', 29.90, 'Wireless ergonomic mouse with adjustable sensitivity.'),
        (16, 'DEMO-016', 'Peripherals', 'Precision Mouse', 44.90, 'High-precision wired mouse for creative work.'),
        (17, 'DEMO-017', 'Peripherals', 'QuietKeys Wireless Keyboard', 39.90, 'Low-profile wireless keyboard for office desks.'),
        (18, 'DEMO-018', 'Peripherals', 'DeskControl Keyboard and Mouse Set', 49.90, 'Matching wireless keyboard and mouse bundle.'),
        (19, 'DEMO-019', 'Peripherals', 'StreamCam HD Webcam', 59.90, '1080p webcam with integrated microphone.'),
        (20, 'DEMO-020', 'Peripherals', 'StudioMic USB Microphone', 89.90, 'USB condenser microphone for meetings and recording.'),
        (21, 'DEMO-021', 'Peripherals', 'DeskPad XL', 19.90, 'Large fabric desk mat with non-slip backing.'),
        (22, 'DEMO-022', 'Networking', 'LinkWave AX Router', 99.90, 'Dual-band Wi-Fi 6 router for home and small offices.'),
        (23, 'DEMO-023', 'Networking', 'MeshPoint Wi-Fi Kit', 179.90, 'Two-node mesh wireless networking kit.'),
        (24, 'DEMO-024', 'Networking', 'NetBridge 8-Port Switch', 39.90, 'Unmanaged eight-port gigabit Ethernet switch.'),
        (25, 'DEMO-025', 'Networking', 'Connect USB Wi-Fi Adapter', 24.90, 'Compact dual-band USB wireless adapter.'),
        (26, 'DEMO-026', 'Networking', 'Ethernet Cable 5m', 9.90, 'Five-metre Cat 6 Ethernet patch cable.'),
        (27, 'DEMO-027', 'Networking', 'LinkWave Range Extender', 49.90, 'Dual-band wireless range extender.'),
        (28, 'DEMO-028', 'Storage', 'Vault 1 TB Portable SSD', 109.90, 'USB-C portable solid-state drive with 1 TB capacity.'),
        (29, 'DEMO-029', 'Storage', 'Vault 2 TB Portable SSD', 189.90, 'Compact high-capacity external solid-state drive.'),
        (30, 'DEMO-030', 'Storage', 'CoreDrive 1 TB NVMe SSD', 79.90, 'Internal M.2 NVMe solid-state drive.'),
        (31, 'DEMO-031', 'Storage', 'CoreDrive 2 TB NVMe SSD', 139.90, 'Internal M.2 NVMe drive for large projects.'),
        (32, 'DEMO-032', 'Storage', 'Archive 4 TB External HDD', 119.90, 'External hard drive for backups and media.'),
        (33, 'DEMO-033', 'Storage', 'PocketFlash 128 GB', 16.90, 'Compact USB flash drive for everyday file transfers.'),
        (34, 'DEMO-034', 'Storage', 'MemoryCard 256 GB', 34.90, 'High-capacity microSD memory card with adapter.'),
        (35, 'DEMO-035', 'Accessories', 'PowerDock USB-C Hub', 49.90, 'Multi-port USB-C hub with HDMI and card reader.'),
        (36, 'DEMO-036', 'Accessories', 'ChargePro 65W Adapter', 39.90, 'Compact USB-C power adapter for compatible laptops.'),
        (37, 'DEMO-037', 'Accessories', 'FlexStand Laptop Stand', 34.90, 'Adjustable aluminium laptop stand.'),
        (38, 'DEMO-038', 'Accessories', 'CarryCase 15 Laptop Bag', 39.90, 'Padded laptop bag with accessory pockets.'),
        (39, 'DEMO-039', 'Accessories', 'PowerGuard 650 UPS', 99.90, 'Battery backup for home office equipment.'),
        (40, 'DEMO-040', 'Accessories', 'CableKit USB-C 2m', 12.90, 'Two-metre USB-C charging and data cable.')
    ) AS catalog(n,sku,category,name,price,description) ORDER BY n LOOP
        SELECT id INTO STRICT cat_id FROM categories WHERE lower(name)=lower(rec.category);
        initial_qty := CASE WHEN rec.n >= 35 THEN rec.n-35 ELSE 25 + (rec.n*13)%56 END;
        INSERT INTO products(sku,name,description,price,quantity,low_stock_threshold,category_id,created_at,updated_at)
        VALUES(rec.sku,rec.name,rec.description,rec.price,initial_qty,5,cat_id,started,started)
        RETURNING id INTO p_id;
        product_ids := array_append(product_ids,p_id);
        INSERT INTO stock_movements(product_id,product_sku,product_name,type,quantity_before,quantity_change,quantity_after,created_at)
        VALUES(p_id,rec.sku,rec.name,'INITIAL_STOCK',0,initial_qty,initial_qty,started);
    END LOOP;

    -- Chronological, internally consistent history over four weeks.
    -- Each daily purchase precedes that day's sales. All timestamps are in the past.
    FOR day_no IN REVERSE 27..0 LOOP
        event_at := anchor - make_interval(days => day_no);
        IF day_no % 3 <> 0 THEN
            order_state := CASE WHEN day_no=1 THEN 'PENDING' WHEN day_no=2 THEN 'ORDERED'
                                WHEN day_no=4 THEN 'CANCELLED' ELSE 'RECEIVED' END;
            created := event_at - INTERVAL '2 hours';
            INSERT INTO purchase_orders(supplier_id,status,total,created_at,updated_at,received_at)
            VALUES(supplier_ids[1+(day_no%8)],order_state,0,created,event_at,
                   CASE WHEN order_state='RECEIVED' THEN event_at ELSE NULL END)
            RETURNING id INTO order_id;
            order_total := 0;
            FOR line_no IN 1..2 LOOP
                idx := 1 + ((day_no*5+line_no*11)%34);
                SELECT * INTO STRICT p FROM products WHERE id=product_ids[idx] FOR UPDATE;
                qty := 8 + ((day_no+line_no*3)%15);
                unit_cost := round(p.price*0.68,2);
                INSERT INTO purchase_order_items(order_id,product_id,product_sku,product_name,quantity,unit_cost)
                VALUES(order_id,p.id,p.sku,p.name,qty,unit_cost);
                order_total := order_total + qty*unit_cost;
                IF order_state='RECEIVED' THEN
                    UPDATE products SET quantity=p.quantity+qty,version=version+1,updated_at=event_at WHERE id=p.id;
                    INSERT INTO stock_movements(product_id,product_sku,product_name,type,quantity_before,quantity_change,quantity_after,order_id,created_at)
                    VALUES(p.id,p.sku,p.name,'PURCHASE_RECEIVED',p.quantity,qty,p.quantity+qty,order_id,event_at);
                END IF;
            END LOOP;
            UPDATE purchase_orders SET total=order_total WHERE id=order_id;
        END IF;

        FOR slot_no IN 1..(CASE WHEN day_no IN (25,18,11,4) THEN 3 ELSE 2 END) LOOP
            created := event_at + make_interval(hours=>slot_no);
            order_state := CASE WHEN day_no=0 AND slot_no=1 THEN 'PENDING'
                                WHEN day_no=0 THEN 'CONFIRMED'
                                WHEN day_no=1 AND slot_no=1 THEN 'SHIPPED'
                                WHEN (day_no+slot_no)%9=0 THEN 'CANCELLED'
                                ELSE 'DELIVERED' END;
            INSERT INTO sales_orders(customer_id,status,total,created_at,updated_at)
            VALUES(customer_ids[1+((day_no*2+slot_no)%15)],order_state,0,created,
                   CASE WHEN order_state='PENDING' THEN created ELSE created+INTERVAL '30 minutes' END)
            RETURNING id INTO order_id;
            order_total := 0;
            first_idx := 1+((day_no+slot_no*3)%12);
            second_idx := 13+((day_no*7+slot_no*5)%22);
            FOR line_no IN 1..2 LOOP
                idx := CASE WHEN line_no=1 THEN first_idx ELSE second_idx END;
                SELECT * INTO STRICT p FROM products WHERE id=product_ids[idx] FOR UPDATE;
                qty := 1+((day_no+slot_no+line_no)%3);
                IF p.quantity < qty THEN
                    RAISE EXCEPTION 'Demo seed would oversell %',p.sku;
                END IF;
                INSERT INTO sales_order_items(order_id,product_id,product_sku,product_name,quantity,unit_price)
                VALUES(order_id,p.id,p.sku,p.name,qty,p.price);
                order_total := order_total+qty*p.price;
                UPDATE products SET quantity=p.quantity-qty,version=version+1,updated_at=created WHERE id=p.id;
                INSERT INTO stock_movements(product_id,product_sku,product_name,type,quantity_before,quantity_change,quantity_after,order_id,created_at)
                VALUES(p.id,p.sku,p.name,'SALE_RESERVED',p.quantity,-qty,p.quantity-qty,order_id,created);
                IF order_state='CANCELLED' THEN
                    UPDATE products SET quantity=p.quantity,version=version+1,updated_at=created+INTERVAL '30 minutes' WHERE id=p.id;
                    INSERT INTO stock_movements(product_id,product_sku,product_name,type,quantity_before,quantity_change,quantity_after,order_id,created_at)
                    VALUES(p.id,p.sku,p.name,'SALE_CANCELLED',p.quantity-qty,qty,p.quantity,order_id,created+INTERVAL '30 minutes');
                END IF;
            END LOOP;
            UPDATE sales_orders SET total=order_total WHERE id=order_id;
        END LOOP;
    END LOOP;

    -- Validate the seed before committing. Only seeded records are checked.
    IF (SELECT count(*) FROM products WHERE id=ANY(product_ids)) <> 40
       OR (SELECT count(*) FROM sales_orders WHERE customer_id=ANY(customer_ids)) <> 60
       OR (SELECT count(*) FROM purchase_orders WHERE supplier_id=ANY(supplier_ids)) <> 18 THEN
        RAISE EXCEPTION 'Unexpected demo record counts';
    END IF;
    IF EXISTS (
        SELECT 1 FROM products prod
        LEFT JOIN stock_movements m ON m.product_id=prod.id
        WHERE prod.id=ANY(product_ids)
        GROUP BY prod.id,prod.quantity
        HAVING prod.quantity <> COALESCE(sum(m.quantity_change),0)
    ) THEN RAISE EXCEPTION 'Demo inventory audit does not balance'; END IF;

    INSERT INTO stockflow_demo_seed_runs(seed_name) VALUES ('portfolio-v1');
    RAISE NOTICE 'Created 40 products, 15 customers, 8 suppliers, 60 sales and 18 purchase orders.';
END
$seed$;
COMMIT;
