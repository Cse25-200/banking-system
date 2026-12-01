package com.bank.dao;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

import static org.junit.jupiter.api.Assertions.assertEquals;
import org.junit.jupiter.api.Test;

class DatabaseTest {

    @Test
    void createTablesBuildsAllFiveTablesAndCanRunTwice() throws SQLException {
        // in-memory database that disappears when the test ends
        Database db = new Database("jdbc:h2:mem:schematest;DB_CLOSE_DELAY=-1");
        db.createTables();
        db.createTables();   // running it a second time must not fail

        try (Connection c = db.getConnection();
             Statement st = c.createStatement();
             ResultSet rs = st.executeQuery(
                     "SELECT COUNT(*) FROM INFORMATION_SCHEMA.TABLES WHERE TABLE_SCHEMA = 'PUBLIC'")) {
            rs.next();
            assertEquals(5, rs.getInt(1));
        }
    }
}