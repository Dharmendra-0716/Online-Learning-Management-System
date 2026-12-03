package main;

import java.sql.Connection;

import util.DBConnection;

/** L11: the old main discarded the connection without closing it. */
public class TestConnection {

    public static void main(String[] args) {
        try (Connection connection = DBConnection.getConnection()) {
            System.out.println("Connected: " + !connection.isClosed());
        } catch (Exception e) {
            System.err.println("Connection failed: " + e.getMessage());
            System.exit(1);
        }
    }
}
