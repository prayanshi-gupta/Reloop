package com.reloop;

import com.reloop.dao.DBConnection;
import com.reloop.exception.DatabaseException;
import com.reloop.seed.DataSeeder;
import com.reloop.server.HttpServerApp;

import java.sql.Connection;
import java.sql.SQLException;

/**
 * Main application entry point for RELOOP.
 * Verifies database connection, applies idempotent demo seeding via DataSeeder,
 * and launches the embedded Java HTTP Server.
 */
public class Main {

    private static final int DEFAULT_PORT = 8080;

    public static void main(String[] args) {
        System.out.println("==================================================");
        System.out.println("   RELOOP: Smart Recycling & Rewards Platform     ");
        System.out.println("   Smart Recycling & Reward Management System     ");
        System.out.println("==================================================");

        // 1. Verify MySQL connectivity and run idempotent seeder
        try (Connection con = DBConnection.getConnection()) {
            System.out.println("[DB] Connected successfully to MySQL: " + con.getMetaData().getURL());
            DataSeeder.seedAll(con);
        } catch (DatabaseException | SQLException e) {
            System.err.println("[DB ERROR] Could not connect to MySQL database.");
            System.err.println("Details: " + e.getMessage());
            System.err.println("Please ensure:");
            System.err.println("  1. MySQL Server is running on localhost:3306");
            System.err.println("  2. 'reloop' database has been created using: database/schema.sql");
            System.err.println("  3. Credentials in 'config/db.properties' are correct.");
            System.exit(1);
        } catch (Exception e) {
            System.err.println("[SEED NOTICE] Warning during startup seeding: " + e.getMessage());
        }

        // 2. Start Java Built-in HTTP Server
        try {
            int port = DEFAULT_PORT;
            if (args.length > 0) {
                try {
                    port = Integer.parseInt(args[0]);
                } catch (NumberFormatException ignored) {}
            }
            HttpServerApp app = new HttpServerApp(port);
            app.start();
        } catch (Exception e) {
            System.err.println("[SERVER ERROR] Failed to start HTTP server: " + e.getMessage());
            e.printStackTrace();
            System.exit(1);
        }
    }
}
