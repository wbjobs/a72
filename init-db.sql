-- Database initialization script for chaos testing platform

CREATE DATABASE IF NOT EXISTS chaosdb;

\c chaosdb;

-- Users table
CREATE TABLE IF NOT EXISTS users (
    id SERIAL PRIMARY KEY,
    username VARCHAR(50) NOT NULL,
    email VARCHAR(100) NOT NULL,
    age INTEGER,
    chaos_color VARCHAR(7),
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

-- Orders table
CREATE TABLE IF NOT EXISTS orders (
    id SERIAL PRIMARY KEY,
    user_id INTEGER REFERENCES users(id),
    product_name VARCHAR(200) NOT NULL,
    amount DECIMAL(10, 2) NOT NULL,
    status VARCHAR(20) DEFAULT 'CREATED',
    chaos_color VARCHAR(7),
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

-- Trace records table
CREATE TABLE IF NOT EXISTS trace_records (
    id SERIAL PRIMARY KEY,
    trace_id VARCHAR(50) NOT NULL,
    chaos_color VARCHAR(7) NOT NULL,
    service_name VARCHAR(50) NOT NULL,
    service_hop INTEGER NOT NULL,
    trace_data TEXT,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

-- Create indexes
CREATE INDEX IF NOT EXISTS idx_users_chaos_color ON users(chaos_color);
CREATE INDEX IF NOT EXISTS idx_orders_chaos_color ON orders(chaos_color);
CREATE INDEX IF NOT EXISTS idx_trace_records_trace_id ON trace_records(trace_id);
CREATE INDEX IF NOT EXISTS idx_trace_records_chaos_color ON trace_records(chaos_color);

GRANT ALL PRIVILEGES ON ALL TABLES IN SCHEMA public TO chaosuser;
GRANT ALL PRIVILEGES ON ALL SEQUENCES IN SCHEMA public TO chaosuser;
