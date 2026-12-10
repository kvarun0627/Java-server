package com.varun.miniserver.db;

import java.sql.*;
import java.util.concurrent.*;

public class ConnectionPool {
    // How long a request may wait for a free connection before giving up.
    // With take() a request waited forever, so a bug that held connections
    // (like update() needing a second one) froze the whole server for good.
    // Same idea as HikariCP's connectionTimeout.
    private static final long CONNECTION_TIMEOUT_MS = 5000;

    private final BlockingQueue<Connection> pool;
    private final String url, username, password;

    public ConnectionPool(String url, String username, String password, int poolSize) throws SQLException {
        this.url = url;
        this.username = username;
        this.password = password;
        pool = new LinkedBlockingQueue<>(poolSize);
        for (int i = 0; i < poolSize; i++) pool.offer(createConnection());
        System.out.println("Connection pool initialized with " + poolSize + " connections.");
    }

    private Connection createConnection() throws SQLException {
        return DriverManager.getConnection(url, username, password);
    }

    public Connection getConnection() throws InterruptedException, SQLTimeoutException {
        Connection c = pool.poll(CONNECTION_TIMEOUT_MS, TimeUnit.MILLISECONDS);
        if (c == null) {
            throw new SQLTimeoutException(
                    "No database connection became free within " + CONNECTION_TIMEOUT_MS + " ms");
        }
        System.out.println("Connection borrowed. Available: " + pool.size());
        return c;
    }

    public void releaseConnection(Connection c) {
        if (c != null) pool.offer(c);
        System.out.println("Connection returned. Available: " + pool.size());
    }

    public void shutdown() {
        while (!pool.isEmpty()) {
            try {
                Connection c = pool.poll();
                if (c != null) c.close();
            } catch (SQLException e) {
                e.printStackTrace();
            }
        }
        System.out.println("Connection pool shutdown.");
    }
}
