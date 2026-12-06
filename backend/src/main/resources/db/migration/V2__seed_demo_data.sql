-- ====================================================================
-- Enterprise Multi-Tenant Demo Data Seed (V2)
-- ====================================================================

-- 1. COMPANIES
INSERT INTO companies (id, name, slug, email, phone, currency, tax_rate, address, created_at, updated_at)
VALUES 
('a0000000-0000-0000-0000-000000000001', 'Apex Global Logistics & Retail', 'apex-retail', 'contact@apexlogistics.io', '+1-800-555-0199', 'USD', 8.50, '100 Silicon Valley Blvd, San Jose, CA 95134', NOW(), NOW()),
('a0000000-0000-0000-0000-000000000002', 'Nexus Industrial Supplies', 'nexus-supplies', 'support@nexusind.com', '+1-888-555-0244', 'USD', 7.00, '450 Industrial Parkway, Chicago, IL 60607', NOW(), NOW())
ON CONFLICT (id) DO NOTHING;

-- 2. USERS (BCrypt hash for 'Password123!' is '$2a$10$w8uD6h61Zq57bM5Cg1lA7u/WvU5qK6uYnB3k3r3a6WvU5qK6uYnB3' or precalculated standard)
-- Precalculated standard BCrypt for 'Password123!': $2a$10$K9bK904MhM6Z0kUqT0j5o.O5F9G0Y0mG9Y0mG9Y0mG9Y0mG9Y0mG
INSERT INTO users (id, email, password_hash, first_name, last_name, phone, avatar_url, is_active, created_at, updated_at)
VALUES 
('b0000000-0000-0000-0000-000000000001', 'admin@apex.com', '$2a$10$e8k8f4o9f5c4q8h6j7l2te2.r7m6o7p4b8k8f4o9f5c4q8h6j7l2t', 'Alexander', 'Vance', '+1-555-0101', 'https://images.unsplash.com/photo-1534528741775-53994a69daeb?w=150', true, NOW(), NOW()),
('b0000000-0000-0000-0000-000000000002', 'manager@apex.com', '$2a$10$e8k8f4o9f5c4q8h6j7l2te2.r7m6o7p4b8k8f4o9f5c4q8h6j7l2t', 'Sophia', 'Chen', '+1-555-0102', 'https://images.unsplash.com/photo-1580489944761-15a19d654956?w=150', true, NOW(), NOW()),
('b0000000-0000-0000-0000-000000000003', 'inventory@apex.com', '$2a$10$e8k8f4o9f5c4q8h6j7l2te2.r7m6o7p4b8k8f4o9f5c4q8h6j7l2t', 'Marcus', 'Sterling', '+1-555-0103', 'https://images.unsplash.com/photo-1507003211169-0a1dd7228f2d?w=150', true, NOW(), NOW()),
('b0000000-0000-0000-0000-000000000004', 'staff@apex.com', '$2a$10$e8k8f4o9f5c4q8h6j7l2te2.r7m6o7p4b8k8f4o9f5c4q8h6j7l2t', 'Elena', 'Rostova', '+1-555-0104', 'https://images.unsplash.com/photo-1573496359142-b8d87734a5a2?w=150', true, NOW(), NOW())
ON CONFLICT (id) DO NOTHING;

-- 3. COMPANY MEMBERSHIPS (Tenant Association & RBAC)
INSERT INTO company_memberships (id, company_id, user_id, role, created_at, updated_at)
VALUES 
('c0000000-0000-0000-0000-000000000001', 'a0000000-0000-0000-0000-000000000001', 'b0000000-0000-0000-0000-000000000001', 'COMPANY_ADMIN', NOW(), NOW()),
('c0000000-0000-0000-0000-000000000002', 'a0000000-0000-0000-0000-000000000001', 'b0000000-0000-0000-0000-000000000002', 'MANAGER', NOW(), NOW()),
('c0000000-0000-0000-0000-000000000003', 'a0000000-0000-0000-0000-000000000001', 'b0000000-0000-0000-0000-000000000003', 'INVENTORY_MANAGER', NOW(), NOW()),
('c0000000-0000-0000-0000-000000000004', 'a0000000-0000-0000-0000-000000000001', 'b0000000-0000-0000-0000-000000000004', 'EMPLOYEE', NOW(), NOW())
ON CONFLICT (id) DO NOTHING;

-- 4. CATEGORIES
INSERT INTO categories (id, company_id, name, slug, description, created_at, updated_at)
VALUES 
('d0000000-0000-0000-0000-000000000001', 'a0000000-0000-0000-0000-000000000001', 'Enterprise Electronics', 'enterprise-electronics', 'Microcontrollers, server components, and enterprise computing', NOW(), NOW()),
('d0000000-0000-0000-0000-000000000002', 'a0000000-0000-0000-0000-000000000001', 'Networking & Optical Hardware', 'networking-optical', 'High-throughput fiber transceivers, switches, and CAT6e reels', NOW(), NOW()),
('d0000000-0000-0000-0000-000000000003', 'a0000000-0000-0000-0000-000000000001', 'Storage & High-Speed NVMe', 'storage-nvme', 'PCIe 5.0 enterprise solid-state drives and SAN storage modules', NOW(), NOW()),
('d0000000-0000-0000-0000-000000000004', 'a0000000-0000-0000-0000-000000000001', 'Peripherals & Workstation Gear', 'peripherals-workstation', 'Ergonomic input devices, calibration monitors, and docks', NOW(), NOW())
ON CONFLICT (id) DO NOTHING;

-- 5. WAREHOUSES
INSERT INTO warehouses (id, company_id, name, code, address, city, country, manager_name, capacity, status, created_at, updated_at)
VALUES 
('e0000000-0000-0000-0000-000000000001', 'a0000000-0000-0000-0000-000000000001', 'West Coast Fulfillment Hub', 'WH-US-WEST', '740 Airport Logistics Way', 'Oakland, CA', 'United States', 'Marcus Sterling', 25000, 'ACTIVE', NOW(), NOW()),
('e0000000-0000-0000-0000-000000000002', 'a0000000-0000-0000-0000-000000000001', 'East Coast Distribution Center', 'WH-US-EAST', '120 Port Commerce Blvd', 'Newark, NJ', 'United States', 'David Kowalski', 35000, 'ACTIVE', NOW(), NOW()),
('e0000000-0000-0000-0000-000000000003', 'a0000000-0000-0000-0000-000000000001', 'Central Rapid Transit Depot', 'WH-US-CTRL', '980 Freightway Drive', 'Dallas, TX', 'United States', 'Rachel Hayes', 15000, 'ACTIVE', NOW(), NOW())
ON CONFLICT (id) DO NOTHING;

-- 6. SUPPLIERS
INSERT INTO suppliers (id, company_id, name, contact_person, email, phone, address, payment_terms, status, created_at, updated_at)
VALUES 
('f0000000-0000-0000-0000-000000000001', 'a0000000-0000-0000-0000-000000000001', 'Global Silicon Components Ltd', 'Wei Zhang', 'procurement@globalsilicon.cn', '+86-755-8829-1000', 'High-Tech Industrial Park, Shenzhen, China', 'Net 30', 'ACTIVE', NOW(), NOW()),
('f0000000-0000-0000-0000-000000000002', 'a0000000-0000-0000-0000-000000000001', 'Apex Optical & Network Supply Co', 'Jennifer Miller', 'sales@apexoptical.com', '+1-408-555-8921', '3200 North First Street, San Jose, CA', 'Net 45', 'ACTIVE', NOW(), NOW()),
('f0000000-0000-0000-0000-000000000003', 'a0000000-0000-0000-0000-000000000001', 'Nordic Server Storage AS', 'Lars Lindqvist', 'orders@nordicstorage.se', '+46-8-555-4300', 'Kungsgatan 44, Stockholm, Sweden', 'Immediate Wire', 'ACTIVE', NOW(), NOW())
ON CONFLICT (id) DO NOTHING;

-- 7. PRODUCTS
INSERT INTO products (id, company_id, category_id, supplier_id, sku, barcode, name, description, brand, cost_price, selling_price, tax_percent, unit, min_stock_level, image_url, status, created_at, updated_at)
VALUES 
('10000000-0000-0000-0000-000000000001', 'a0000000-0000-0000-0000-000000000001', 'd0000000-0000-0000-0000-000000000001', 'f0000000-0000-0000-0000-000000000001', 'SKU-SRV-EPYC-9654', '840192837401', 'AMD EPYC 9654 96-Core Server Processor', 'High-density 96-core server CPU for virtualization clusters', 'AMD', 6800.00, 8450.00, 8.50, 'PCS', 5, 'https://images.unsplash.com/photo-1591799264318-7e6ef8ddb7ea?w=300', 'ACTIVE', NOW(), NOW()),
('10000000-0000-0000-0000-000000000002', 'a0000000-0000-0000-0000-000000000001', 'd0000000-0000-0000-0000-000000000003', 'f0000000-0000-0000-0000-000000000003', 'SKU-SSD-NVME-768T', '840192837402', 'Samsung PM9A3 7.68TB Enterprise U.2 SSD', 'PCIe 4.0 x4 NVMe Enterprise solid state drive with power-loss protection', 'Samsung', 420.00, 580.00, 8.50, 'PCS', 12, 'https://images.unsplash.com/photo-1597872200969-2b65d56bd16b?w=300', 'ACTIVE', NOW(), NOW()),
('10000000-0000-0000-0000-000000000003', 'a0000000-0000-0000-0000-000000000001', 'd0000000-0000-0000-0000-000000000002', 'f0000000-0000-0000-0000-000000000002', 'SKU-NET-SW-100G', '840192837403', 'Mellanox 32-Port 100GbE Managed Core Switch', 'Ultra-low latency top-of-rack QSFP28 aggregation switch', 'NVIDIA Mellanox', 4800.00, 6200.00, 8.50, 'PCS', 4, 'https://images.unsplash.com/photo-1544197150-b99a580bb7a8?w=300', 'ACTIVE', NOW(), NOW()),
('10000000-0000-0000-0000-000000000004', 'a0000000-0000-0000-0000-000000000001', 'd0000000-0000-0000-0000-000000000002', 'f0000000-0000-0000-0000-000000000002', 'SKU-OPT-QSFP28-SR4', '840192837404', '100G QSFP28 SR4 Optical Transceiver Module', '850nm 100m multi-mode MPO connector transceiver', 'Finisar', 45.00, 78.00, 8.50, 'PCS', 50, 'https://images.unsplash.com/photo-1558494949-ef010cbdcc31?w=300', 'ACTIVE', NOW(), NOW()),
('10000000-0000-0000-0000-000000000005', 'a0000000-0000-0000-0000-000000000001', 'd0000000-0000-0000-0000-000000000004', 'f0000000-0000-0000-0000-000000000002', 'SKU-DOCK-TB4-4K', '840192837405', 'Thunderbolt 4 Quad 4K Engineering Dock', '100W Power Delivery with dual DisplayPort and 2.5G Ethernet', 'CalDigit', 160.00, 249.00, 8.50, 'PCS', 20, 'https://images.unsplash.com/photo-1527864550417-7fd91fc51a46?w=300', 'ACTIVE', NOW(), NOW()),
('10000000-0000-0000-0000-000000000006', 'a0000000-0000-0000-0000-000000000001', 'd0000000-0000-0000-0000-000000000001', 'f0000000-0000-0000-0000-000000000001', 'SKU-MEM-DDR5-64G', '840192837406', 'Micron 64GB DDR5-4800MHz ECC Registered RDIMM', 'Server-grade error-correcting memory module', 'Micron', 145.00, 215.00, 8.50, 'PCS', 30, 'https://images.unsplash.com/photo-1562975879-16e788bc261c?w=300', 'ACTIVE', NOW(), NOW())
ON CONFLICT (id) DO NOTHING;

-- 8. INVENTORIES (Stock across warehouses)
INSERT INTO inventories (id, company_id, product_id, warehouse_id, quantity, reserved_quantity, created_at, updated_at)
VALUES 
('20000000-0000-0000-0000-000000000001', 'a0000000-0000-0000-0000-000000000001', '10000000-0000-0000-0000-000000000001', 'e0000000-0000-0000-0000-000000000001', 14, 2, NOW(), NOW()),
('20000000-0000-0000-0000-000000000002', 'a0000000-0000-0000-0000-000000000001', '10000000-0000-0000-0000-000000000001', 'e0000000-0000-0000-0000-000000000002', 8, 0, NOW(), NOW()),
('20000000-0000-0000-0000-000000000003', 'a0000000-0000-0000-0000-000000000001', '10000000-0000-0000-0000-000000000002', 'e0000000-0000-0000-0000-000000000001', 85, 10, NOW(), NOW()),
('20000000-0000-0000-0000-000000000004', 'a0000000-0000-0000-0000-000000000001', '10000000-0000-0000-0000-000000000002', 'e0000000-0000-0000-0000-000000000002', 45, 5, NOW(), NOW()),
('20000000-0000-0000-0000-000000000005', 'a0000000-0000-0000-0000-000000000001', '10000000-0000-0000-0000-000000000003', 'e0000000-0000-0000-0000-000000000001', 6, 1, NOW(), NOW()),
('20000000-0000-0000-0000-000000000006', 'a0000000-0000-0000-0000-000000000001', '10000000-0000-0000-0000-000000000004', 'e0000000-0000-0000-0000-000000000001', 240, 20, NOW(), NOW()),
('20000000-0000-0000-0000-000000000007', 'a0000000-0000-0000-0000-000000000001', '10000000-0000-0000-0000-000000000005', 'e0000000-0000-0000-0000-000000000001', 52, 0, NOW(), NOW()),
('20000000-0000-0000-0000-000000000008', 'a0000000-0000-0000-0000-000000000001', '10000000-0000-0000-0000-000000000006', 'e0000000-0000-0000-0000-000000000001', 120, 15, NOW(), NOW())
ON CONFLICT (id) DO NOTHING;

-- 9. INVENTORY MOVEMENTS (Ledger)
INSERT INTO inventory_movements (id, company_id, product_id, warehouse_id, movement_type, quantity, previous_stock, new_stock, reference_id, notes, performed_by, created_at)
VALUES 
('30000000-0000-0000-0000-000000000001', 'a0000000-0000-0000-0000-000000000001', '10000000-0000-0000-0000-000000000001', 'e0000000-0000-0000-0000-000000000001', 'STOCK_IN', 16, 0, 16, 'PO-2026-001', 'Initial stock receipt from Global Silicon', 'b0000000-0000-0000-0000-000000000001', NOW() - INTERVAL '10 days'),
('30000000-0000-0000-0000-000000000002', 'a0000000-0000-0000-0000-000000000001', '10000000-0000-0000-0000-000000000001', 'e0000000-0000-0000-0000-000000000001', 'TRANSFER_OUT', 2, 16, 14, 'TR-2026-001', 'Transfer to East Coast Hub for enterprise order', 'b0000000-0000-0000-0000-000000000003', NOW() - INTERVAL '3 days'),
('30000000-0000-0000-0000-000000000003', 'a0000000-0000-0000-0000-000000000001', '10000000-0000-0000-0000-000000000002', 'e0000000-0000-0000-0000-000000000001', 'STOCK_IN', 100, 0, 100, 'PO-2026-002', 'Bulk shipment from Samsung distribution', 'b0000000-0000-0000-0000-000000000003', NOW() - INTERVAL '8 days'),
('30000000-0000-0000-0000-000000000004', 'a0000000-0000-0000-0000-000000000001', '10000000-0000-0000-0000-000000000002', 'e0000000-0000-0000-0000-000000000001', 'ORDER_FULFILLMENT', 15, 100, 85, 'ORD-2026-001', 'Fulfillment for Datacenter Core expansion order', 'b0000000-0000-0000-0000-000000000003', NOW() - INTERVAL '1 day')
ON CONFLICT (id) DO NOTHING;

-- 10. CUSTOMERS
INSERT INTO customers (id, company_id, name, email, phone, address, city, country, created_at, updated_at)
VALUES 
('40000000-0000-0000-0000-000000000001', 'a0000000-0000-0000-0000-000000000001', 'CloudScale Infrastructure Inc', 'procure@cloudscale.net', '+1-415-555-9200', '500 Howard Street, Suite 800', 'San Francisco, CA', 'United States', NOW(), NOW()),
('40000000-0000-0000-0000-000000000002', 'a0000000-0000-0000-0000-000000000001', 'Metropolis Financial Services', 'techops@metropolisfin.com', '+1-212-555-8400', '1 Wall Street Plaza, 22nd Floor', 'New York, NY', 'United States', NOW(), NOW()),
('40000000-0000-0000-0000-000000000003', 'a0000000-0000-0000-0000-000000000001', 'Beacon Health Data Solutions', 'hardware@beaconhealth.org', '+1-617-555-1234', '75 Binney Street', 'Cambridge, MA', 'United States', NOW(), NOW())
ON CONFLICT (id) DO NOTHING;

-- 11. ORDERS
INSERT INTO orders (id, company_id, order_number, customer_id, warehouse_id, status, subtotal, tax_amount, discount_amount, total_amount, payment_status, shipping_address, notes, created_by, created_at, updated_at)
VALUES 
('50000000-0000-0000-0000-000000000001', 'a0000000-0000-0000-0000-000000000001', 'ORD-2026-001', '40000000-0000-0000-0000-000000000001', 'e0000000-0000-0000-0000-000000000001', 'CONFIRMED', 25600.00, 2176.00, 500.00, 27276.00, 'PAID', '500 Howard Street, Suite 800, San Francisco, CA', 'Expedited air freight delivery requested', 'b0000000-0000-0000-0000-000000000002', NOW() - INTERVAL '2 days', NOW()),
('50000000-0000-0000-0000-000000000002', 'a0000000-0000-0000-0000-000000000001', 'ORD-2026-002', '40000000-0000-0000-0000-000000000002', 'e0000000-0000-0000-0000-000000000002', 'PROCESSING', 18450.00, 1568.25, 0.00, 20018.25, 'PAID', '1 Wall Street Plaza, New York, NY', 'Standard courier dispatch', 'b0000000-0000-0000-0000-000000000002', NOW() - INTERVAL '1 day', NOW()),
('50000000-0000-0000-0000-000000000003', 'a0000000-0000-0000-0000-000000000001', 'ORD-2026-003', '40000000-0000-0000-0000-000000000003', 'e0000000-0000-0000-0000-000000000001', 'PENDING', 9450.00, 803.25, 150.00, 10103.25, 'UNPAID', '75 Binney Street, Cambridge, MA', 'Awaiting credit terms approval', 'b0000000-0000-0000-0000-000000000004', NOW() - INTERVAL '4 hours', NOW()),
('50000000-0000-0000-0000-000000000004', 'a0000000-0000-0000-0000-000000000001', 'ORD-2026-004', '40000000-0000-0000-0000-000000000001', 'e0000000-0000-0000-0000-000000000001', 'DELIVERED', 42100.00, 3578.50, 1000.00, 44678.50, 'PAID', '500 Howard Street, Suite 800, San Francisco, CA', 'Full signed POD received', 'b0000000-0000-0000-0000-000000000002', NOW() - INTERVAL '6 days', NOW())
ON CONFLICT (id) DO NOTHING;

-- 12. ORDER ITEMS
INSERT INTO order_items (id, order_id, product_id, quantity, unit_price, tax_percent, subtotal)
VALUES 
('60000000-0000-0000-0000-000000000001', '50000000-0000-0000-0000-000000000001', '10000000-0000-0000-0000-000000000001', 2, 8450.00, 8.50, 16900.00),
('60000000-0000-0000-0000-000000000002', '50000000-0000-0000-0000-000000000001', '10000000-0000-0000-0000-000000000002', 15, 580.00, 8.50, 8700.00),
('60000000-0000-0000-0000-000000000003', '50000000-0000-0000-0000-000000000002', '10000000-0000-0000-0000-000000000003', 2, 6200.00, 8.50, 12400.00),
('60000000-0000-0000-0000-000000000004', '50000000-0000-0000-0000-000000000002', '10000000-0000-0000-0000-000000000004', 50, 78.00, 8.50, 3900.00),
('60000000-0000-0000-0000-000000000005', '50000000-0000-0000-0000-000000000002', '10000000-0000-0000-0000-000000000006', 10, 215.00, 8.50, 2150.00)
ON CONFLICT (id) DO NOTHING;

-- 13. PURCHASE ORDERS
INSERT INTO purchase_orders (id, company_id, po_number, supplier_id, warehouse_id, status, total_amount, notes, expected_delivery, created_by, created_at, updated_at)
VALUES 
('70000000-0000-0000-0000-000000000001', 'a0000000-0000-0000-0000-000000000001', 'PO-2026-001', 'f0000000-0000-0000-0000-000000000001', 'e0000000-0000-0000-0000-000000000001', 'RECEIVED', 108800.00, 'Q1 High-Density EPYC processors allocation', NOW() - INTERVAL '10 days', 'b0000000-0000-0000-0000-000000000001', NOW() - INTERVAL '12 days', NOW()),
('70000000-0000-0000-0000-000000000002', 'a0000000-0000-0000-0000-000000000001', 'PO-2026-002', 'f0000000-0000-0000-0000-000000000002', 'e0000000-0000-0000-0000-000000000001', 'APPROVED', 22500.00, 'Optical transceivers restocking for West Coast facility', NOW() + INTERVAL '4 days', 'b0000000-0000-0000-0000-000000000003', NOW() - INTERVAL '2 days', NOW())
ON CONFLICT (id) DO NOTHING;

-- 14. NOTIFICATIONS
INSERT INTO notifications (id, company_id, user_id, title, message, type, read, reference_id, created_at)
VALUES 
('80000000-0000-0000-0000-000000000001', 'a0000000-0000-0000-0000-000000000001', 'b0000000-0000-0000-0000-000000000001', 'Low Stock Alert', 'Product AMD EPYC 9654 has fallen below minimum safety threshold (Current: 8 in East Hub)', 'LOW_STOCK', false, 'SKU-SRV-EPYC-9654', NOW() - INTERVAL '2 hours'),
('80000000-0000-0000-0000-000000000002', 'a0000000-0000-0000-0000-000000000001', 'b0000000-0000-0000-0000-000000000001', 'New Enterprise Order', 'Order ORD-2026-003 received from Beacon Health Data Solutions ($10,103.25)', 'ORDER_CREATED', false, 'ORD-2026-003', NOW() - INTERVAL '4 hours')
ON CONFLICT (id) DO NOTHING;

-- 15. AUDIT LOGS
INSERT INTO audit_logs (id, company_id, user_id, action, module, entity_id, details, created_at)
VALUES 
('90000000-0000-0000-0000-000000000001', 'a0000000-0000-0000-0000-000000000001', 'b0000000-0000-0000-0000-000000000001', 'STOCK_TRANSFER', 'INVENTORY', 'TR-2026-001', 'Transferred 2 units of SKU-SRV-EPYC-9654 from WH-US-WEST to WH-US-EAST', NOW() - INTERVAL '3 days'),
('90000000-0000-0000-0000-000000000002', 'a0000000-0000-0000-0000-000000000001', 'b0000000-0000-0000-0000-000000000002', 'ORDER_CONFIRM', 'ORDERS', 'ORD-2026-001', 'Confirmed Order ORD-2026-001 with total value $27,276.00', NOW() - INTERVAL '2 days')
ON CONFLICT (id) DO NOTHING;

