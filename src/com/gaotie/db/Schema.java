package com.gaotie.db;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;

public final class Schema {
    private Schema() {
    }

    public static void initialize(Connection conn) throws Exception {
        try (Statement st = conn.createStatement()) {
            st.execute("CREATE TABLE IF NOT EXISTS users ("
                    + "id BIGINT PRIMARY KEY AUTO_INCREMENT,"
                    + "username VARCHAR(50) NOT NULL,"
                    + "phone VARCHAR(20) NOT NULL UNIQUE,"
                    + "password_hash VARCHAR(80) NOT NULL,"
                    + "real_name VARCHAR(50),"
                    + "role VARCHAR(20) NOT NULL DEFAULT 'USER',"
                    + "created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP"
                    + ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4");
            st.execute("CREATE TABLE IF NOT EXISTS passengers ("
                    + "id BIGINT PRIMARY KEY AUTO_INCREMENT,"
                    + "user_id BIGINT NOT NULL,"
                    + "name VARCHAR(50) NOT NULL,"
                    + "id_no VARCHAR(30) NOT NULL,"
                    + "phone VARCHAR(20) NOT NULL,"
                    + "verified TINYINT NOT NULL DEFAULT 1,"
                    + "created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,"
                    + "FOREIGN KEY(user_id) REFERENCES users(id) ON DELETE CASCADE"
                    + ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4");
            st.execute("CREATE TABLE IF NOT EXISTS trains ("
                    + "id BIGINT PRIMARY KEY AUTO_INCREMENT,"
                    + "train_no VARCHAR(20) NOT NULL,"
                    + "train_type VARCHAR(20) NOT NULL,"
                    + "origin_station VARCHAR(50) NOT NULL,"
                    + "dest_station VARCHAR(50) NOT NULL,"
                    + "depart_time DATETIME NOT NULL,"
                    + "arrive_time DATETIME NOT NULL,"
                    + "created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP"
                    + ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4");
            st.execute("CREATE TABLE IF NOT EXISTS train_seats ("
                    + "id BIGINT PRIMARY KEY AUTO_INCREMENT,"
                    + "train_id BIGINT NOT NULL,"
                    + "seat_type VARCHAR(20) NOT NULL,"
                    + "carriage_no VARCHAR(10) NOT NULL,"
                    + "seat_no VARCHAR(10) NOT NULL,"
                    + "price DECIMAL(10,2) NOT NULL,"
                    + "status VARCHAR(20) NOT NULL DEFAULT 'AVAILABLE',"
                    + "locked_until DATETIME NULL,"
                    + "order_id BIGINT NULL,"
                    + "UNIQUE KEY uk_train_seat(train_id, carriage_no, seat_no),"
                    + "INDEX idx_train_type_status(train_id, seat_type, status),"
                    + "FOREIGN KEY(train_id) REFERENCES trains(id) ON DELETE CASCADE"
                    + ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4");
            st.execute("CREATE TABLE IF NOT EXISTS orders ("
                    + "id BIGINT PRIMARY KEY AUTO_INCREMENT,"
                    + "order_no VARCHAR(32) NOT NULL UNIQUE,"
                    + "user_id BIGINT NOT NULL,"
                    + "train_id BIGINT NOT NULL,"
                    + "total_amount DECIMAL(10,2) NOT NULL,"
                    + "status VARCHAR(20) NOT NULL,"
                    + "pay_deadline DATETIME NULL,"
                    + "pay_method VARCHAR(30),"
                    + "created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,"
                    + "paid_at DATETIME NULL,"
                    + "FOREIGN KEY(user_id) REFERENCES users(id),"
                    + "FOREIGN KEY(train_id) REFERENCES trains(id)"
                    + ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4");
            st.execute("CREATE TABLE IF NOT EXISTS tickets ("
                    + "id BIGINT PRIMARY KEY AUTO_INCREMENT,"
                    + "order_id BIGINT NOT NULL,"
                    + "passenger_id BIGINT NOT NULL,"
                    + "seat_id BIGINT NOT NULL,"
                    + "passenger_name VARCHAR(50) NOT NULL,"
                    + "id_no VARCHAR(30) NOT NULL,"
                    + "seat_type VARCHAR(20) NOT NULL,"
                    + "price DECIMAL(10,2) NOT NULL,"
                    + "status VARCHAR(20) NOT NULL,"
                    + "FOREIGN KEY(order_id) REFERENCES orders(id) ON DELETE CASCADE,"
                    + "FOREIGN KEY(passenger_id) REFERENCES passengers(id),"
                    + "FOREIGN KEY(seat_id) REFERENCES train_seats(id)"
                    + ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4");
            st.execute("CREATE TABLE IF NOT EXISTS payments ("
                    + "id BIGINT PRIMARY KEY AUTO_INCREMENT,"
                    + "order_id BIGINT NOT NULL,"
                    + "method VARCHAR(30) NOT NULL,"
                    + "amount DECIMAL(10,2) NOT NULL,"
                    + "status VARCHAR(20) NOT NULL,"
                    + "created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,"
                    + "FOREIGN KEY(order_id) REFERENCES orders(id) ON DELETE CASCADE"
                    + ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4");
            st.execute("CREATE TABLE IF NOT EXISTS notifications ("
                    + "id BIGINT PRIMARY KEY AUTO_INCREMENT,"
                    + "user_id BIGINT NOT NULL,"
                    + "title VARCHAR(80) NOT NULL,"
                    + "content VARCHAR(500) NOT NULL,"
                    + "read_flag TINYINT NOT NULL DEFAULT 0,"
                    + "created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,"
                    + "FOREIGN KEY(user_id) REFERENCES users(id) ON DELETE CASCADE"
                    + ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4");
        }
        seed(conn);
    }

    private static void seed(Connection conn) throws Exception {
        try (Statement st = conn.createStatement();
             ResultSet rs = st.executeQuery("SELECT COUNT(*) FROM trains")) {
            rs.next();
            if (rs.getLong(1) > 0) {
                return;
            }
        }

        Object[][] routes = new Object[][]{
                {"G861", "高铁", "北京", "重庆", 8, 35, 16, 42, new BigDecimal("1220.00"), new BigDecimal("760.00")},
                {"G53", "高铁", "北京", "重庆", 10, 5, 18, 10, new BigDecimal("1288.00"), new BigDecimal("805.00")},
                {"G318", "高铁", "上海", "重庆", 9, 18, 21, 10, new BigDecimal("1350.00"), new BigDecimal("845.00")},
                {"D955", "动车", "成都", "重庆", 7, 20, 9, 15, new BigDecimal("154.00"), new BigDecimal("96.00")},
                {"G8701", "高铁", "成都", "重庆", 14, 10, 15, 38, new BigDecimal("168.00"), new BigDecimal("105.00")},
                {"G75", "高铁", "广州", "重庆", 11, 50, 19, 32, new BigDecimal("1162.00"), new BigDecimal("726.00")},
                {"G2866", "高铁", "重庆", "北京", 8, 10, 16, 21, new BigDecimal("1220.00"), new BigDecimal("760.00")},
                {"G1975", "高铁", "重庆", "上海", 8, 45, 20, 38, new BigDecimal("1350.00"), new BigDecimal("845.00")}
        };
        LocalDate today = LocalDate.now();
        for (int day = 1; day <= 5; day++) {
            for (Object[] r : routes) {
                long trainId = insertTrain(conn, r, today.plusDays(day));
                insertSeats(conn, trainId, (BigDecimal) r[8], (BigDecimal) r[9]);
            }
        }
    }

    private static long insertTrain(Connection conn, Object[] r, LocalDate date) throws Exception {
        String sql = "INSERT INTO trains(train_no, train_type, origin_station, dest_station, depart_time, arrive_time) VALUES(?,?,?,?,?,?)";
        try (PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            LocalDateTime depart = date.atTime((Integer) r[4], (Integer) r[5]);
            LocalDateTime arrive = date.atTime((Integer) r[6], (Integer) r[7]);
            ps.setString(1, (String) r[0]);
            ps.setString(2, (String) r[1]);
            ps.setString(3, (String) r[2]);
            ps.setString(4, (String) r[3]);
            ps.setTimestamp(5, Timestamp.valueOf(depart));
            ps.setTimestamp(6, Timestamp.valueOf(arrive));
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                keys.next();
                return keys.getLong(1);
            }
        }
    }

    private static void insertSeats(Connection conn, long trainId, BigDecimal firstPrice, BigDecimal secondPrice) throws Exception {
        String sql = "INSERT INTO train_seats(train_id, seat_type, carriage_no, seat_no, price) VALUES(?,?,?,?,?)";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            for (int i = 1; i <= 20; i++) {
                addSeat(ps, trainId, "一等座", "01", String.format("%02d%s", (i + 3) / 4, "ABCD".charAt((i - 1) % 4)), firstPrice);
            }
            for (int i = 1; i <= 60; i++) {
                addSeat(ps, trainId, "二等座", "02", String.format("%02d%s", (i + 4) / 5, "ABCDF".charAt((i - 1) % 5)), secondPrice);
            }
            for (int i = 1; i <= 15; i++) {
                addSeat(ps, trainId, "无座", "00", String.format("W%02d", i), secondPrice.multiply(new BigDecimal("0.85")));
            }
            ps.executeBatch();
        }
    }

    private static void addSeat(PreparedStatement ps, long trainId, String type, String carriage, String seat, BigDecimal price) throws Exception {
        ps.setLong(1, trainId);
        ps.setString(2, type);
        ps.setString(3, carriage);
        ps.setString(4, seat);
        ps.setBigDecimal(5, price);
        ps.addBatch();
    }
}

