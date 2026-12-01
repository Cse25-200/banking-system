package com.bank.dao;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

import com.bank.model.BankAdministrator;

/** Saves and loads bank administrators. */
public class AdministratorDAO {
    private static final String SELECT = """
            SELECT a.staff_id, u.user_id, u.username, u.password_hash
            FROM administrators a
            JOIN users u ON u.user_id = a.user_id
            """;

    private final Database database;

    public AdministratorDAO(Database database) {
        this.database = database;
    }

    public void save(BankAdministrator admin) {
        try (Connection con = database.getConnection()) {
            con.setAutoCommit(false);
            try {
                try (PreparedStatement ps = con.prepareStatement(
                        "INSERT INTO users (user_id, username, password_hash, user_role) VALUES (?, ?, ?, ?)")) {
                    ps.setInt(1, admin.getUserId());
                    ps.setString(2, admin.getUsername());
                    ps.setString(3, admin.getPasswordHash());
                    ps.setString(4, admin.getRole().name());
                    ps.executeUpdate();
                }
                try (PreparedStatement ps = con.prepareStatement(
                        "INSERT INTO administrators (user_id, staff_id) VALUES (?, ?)")) {
                    ps.setInt(1, admin.getUserId());
                    ps.setString(2, admin.getStaffId());
                    ps.executeUpdate();
                }
                con.commit();
            } catch (SQLException | RuntimeException e) {
                con.rollback();
                throw e;
            }
        } catch (SQLException e) {
            throw new DataAccessException("Could not save administrator " + admin.getUsername(), e);
        }
    }

    /** Returns the administrator with this username, or null. */
    public BankAdministrator findByUsername(String username) {
        return queryOne(SELECT + " WHERE u.username = ?", username);
    }

    /** Returns the first administrator in the database, or null if there are none. */
    public BankAdministrator findFirst() {
        return queryOne(SELECT + " ORDER BY u.user_id LIMIT 1");
    }

    private BankAdministrator queryOne(String sql, String... params) {
        try (Connection con = database.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            for (int i = 0; i < params.length; i++) {
                ps.setString(i + 1, params[i]);
            }
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) return null;
                return new BankAdministrator(rs.getInt("user_id"), rs.getString("username"),
                        rs.getString("password_hash"), true, rs.getString("staff_id"));
            }
        } catch (SQLException e) {
            throw new DataAccessException("Could not read administrator", e);
        }
    }
}
