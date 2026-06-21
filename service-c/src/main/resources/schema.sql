-- Drop existing tables
DROP TABLE IF EXISTS orders;
DROP TABLE IF EXISTS users;
DROP TABLE IF EXISTS trace_records;

-- Users table with chaos_color column
CREATE TABLE users (
    id SERIAL PRIMARY KEY,
    username VARCHAR(50) NOT NULL,
    email VARCHAR(100) NOT NULL,
    age INTEGER,
    chaos_color VARCHAR(7),
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

-- Orders table with chaos_color column
CREATE TABLE orders (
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
CREATE TABLE trace_records (
    id SERIAL PRIMARY KEY,
    trace_id VARCHAR(50) NOT NULL,
    chaos_color VARCHAR(7) NOT NULL,
    service_name VARCHAR(50) NOT NULL,
    service_hop INTEGER NOT NULL,
    trace_data TEXT,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

-- Create indexes
CREATE INDEX idx_users_chaos_color ON users(chaos_color);
CREATE INDEX idx_orders_chaos_color ON orders(chaos_color);
CREATE INDEX idx_trace_records_trace_id ON trace_records(trace_id);
CREATE INDEX idx_trace_records_chaos_color ON trace_records(chaos_color);

-- Insert test data
INSERT INTO users (username, email, age, chaos_color) VALUES
    ('testuser1', 'user1@example.com', 25, NULL),
    ('testuser2', 'user2@example.com', 30, NULL);
