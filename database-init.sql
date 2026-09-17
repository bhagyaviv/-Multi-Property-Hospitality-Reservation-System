-- Database Initialization Script for Multi-Property Hospitality Reservation System
CREATE DATABASE IF NOT EXISTS hospitality_user_db;
CREATE DATABASE IF NOT EXISTS hospitality_property_db;
CREATE DATABASE IF NOT EXISTS hospitality_room_db;
CREATE DATABASE IF NOT EXISTS hospitality_booking_db;
CREATE DATABASE IF NOT EXISTS hospitality_notification_db;

-- Use user DB
USE hospitality_user_db;
CREATE TABLE IF NOT EXISTS users (
    user_id BIGINT AUTO_INCREMENT PRIMARY KEY,
    name VARCHAR(100) NOT NULL,
    email VARCHAR(100) NOT NULL UNIQUE,
    password VARCHAR(255) NOT NULL,
    role VARCHAR(20) NOT NULL DEFAULT 'USER',
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

-- Use property DB
USE hospitality_property_db;
CREATE TABLE IF NOT EXISTS properties (
    property_id BIGINT AUTO_INCREMENT PRIMARY KEY,
    name VARCHAR(150) NOT NULL,
    location VARCHAR(150) NOT NULL,
    description TEXT,
    contact VARCHAR(100) NOT NULL
);

-- Use room DB
USE hospitality_room_db;
CREATE TABLE IF NOT EXISTS rooms (
    room_id BIGINT AUTO_INCREMENT PRIMARY KEY,
    property_id BIGINT NOT NULL,
    room_number VARCHAR(50) NOT NULL,
    room_type VARCHAR(50) NOT NULL,
    price DOUBLE NOT NULL,
    capacity INT NOT NULL,
    availability_status VARCHAR(30) NOT NULL DEFAULT 'AVAILABLE',
    INDEX idx_property (property_id),
    INDEX idx_availability (availability_status)
);

-- Use booking DB
USE hospitality_booking_db;
CREATE TABLE IF NOT EXISTS bookings (
    booking_id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    room_id BIGINT NOT NULL,
    check_in_date DATE NOT NULL,
    check_out_date DATE NOT NULL,
    booking_date TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    status VARCHAR(30) NOT NULL DEFAULT 'CONFIRMED',
    INDEX idx_room_dates (room_id, check_in_date, check_out_date, status),
    INDEX idx_user (user_id)
);

-- Use notification DB
USE hospitality_notification_db;
CREATE TABLE IF NOT EXISTS notifications (
    notification_id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    booking_id BIGINT NOT NULL,
    message TEXT NOT NULL,
    type VARCHAR(50) NOT NULL,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    status VARCHAR(30) NOT NULL DEFAULT 'UNREAD',
    INDEX idx_user_notif (user_id)
);
