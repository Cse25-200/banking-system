package com.bank.dao;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;

import com.bank.model.CompanyCustomer;
import com.bank.model.Customer;
import com.bank.model.IndividualCustomer;

/** Saves, loads, updates and deletes customers (individual and company). */
public class CustomerDAO {
    private static final String SELECT = """
            SELECT c.customer_id, c.user_id, c.customer_type, c.address, c.phone_number,
                   c.email, c.first_name, c.surname, c.id_number, c.employed,
                   c.company_name, c.registration_number, u.username, u.password_hash
            FROM customers c
            JOIN users u ON u.user_id = c.user_id
            """;

    private final Database database;

    public CustomerDAO(Database database) {
        this.database = database;
    }

    // ---------------- Create ----------------

    /** Saves the customer's login (users table) and details (customers table) together. */
    public void save(Customer customer) {
        try (Connection con = database.getConnection()) {
            con.setAutoCommit(false);
            try {
                insertUser(con, customer);
                insertCustomer(con, customer);
                con.commit();
            } catch (SQLException | RuntimeException e) {
                con.rollback();   // nothing is saved if either insert fails
                throw e;
            }
        } catch (SQLException e) {
            throw new DataAccessException("Could not save customer " + customer.getCustomerId(), e);
        }
    }

    private void insertUser(Connection con, Customer c) throws SQLException {
        String sql = "INSERT INTO users (user_id, username, password_hash, user_role) VALUES (?, ?, ?, ?)";
        try (PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, c.getUserId());
            ps.setString(2, c.getUsername());
            ps.setString(3, c.getPasswordHash());
            ps.setString(4, c.getRole().name());
            ps.executeUpdate();
        }
    }

    private void insertCustomer(Connection con, Customer c) throws SQLException {
        String sql = """
                INSERT INTO customers (customer_id, user_id, customer_type, address, phone_number,
                    email, first_name, surname, id_number, employed, company_name, registration_number)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """;
        try (PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, c.getCustomerId());
            ps.setInt(2, c.getUserId());
            ps.setString(4, c.getAddress());
            ps.setString(5, c.getPhoneNumber());
            ps.setString(6, c.getEmail());

            if (c instanceof IndividualCustomer individual) {
                ps.setString(3, "INDIVIDUAL");
                ps.setString(7, individual.getFirstName());
                ps.setString(8, individual.getSurname());
                ps.setString(9, individual.getIdNumber());
                ps.setBoolean(10, individual.isEmployed());
                ps.setNull(11, Types.VARCHAR);
                ps.setNull(12, Types.VARCHAR);
            } else if (c instanceof CompanyCustomer company) {
                ps.setString(3, "COMPANY");
                ps.setNull(7, Types.VARCHAR);
                ps.setNull(8, Types.VARCHAR);
                ps.setNull(9, Types.VARCHAR);
                ps.setNull(10, Types.BOOLEAN);
                ps.setString(11, company.getCompanyName());
                ps.setString(12, company.getRegistrationNumber());
            } else {
                throw new IllegalArgumentException("Unknown customer type");
            }
            ps.executeUpdate();
        }
    }

    // ---------------- Read ----------------

    /** Returns the customer with this ID, or null if there is none. (Accounts are loaded by AccountDAO.) */
    public Customer findById(String customerId) {
        List<Customer> found = query(SELECT + " WHERE c.customer_id = ?", customerId);
        return found.isEmpty() ? null : found.get(0);
    }

    public Customer findByUsername(String username) {
        List<Customer> found = query(SELECT + " WHERE u.username = ?", username);
        return found.isEmpty() ? null : found.get(0);
    }

    public List<Customer> findAll() {
        return query(SELECT + " ORDER BY c.customer_id");
    }

    private List<Customer> query(String sql, String... params) {
        try (Connection con = database.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            for (int i = 0; i < params.length; i++) {
                ps.setString(i + 1, params[i]);
            }
            try (ResultSet rs = ps.executeQuery()) {
                List<Customer> result = new ArrayList<>();
                while (rs.next()) {
                    result.add(map(rs));
                }
                return result;
            }
        } catch (SQLException e) {
            throw new DataAccessException("Could not read customers", e);
        }
    }

    /** Turns one database row back into an IndividualCustomer or CompanyCustomer. */
    private Customer map(ResultSet rs) throws SQLException {
        int userId = rs.getInt("user_id");
        String username = rs.getString("username");
        String passwordHash = rs.getString("password_hash");
        String customerId = rs.getString("customer_id");
        String address = rs.getString("address");
        String phone = rs.getString("phone_number");
        String email = rs.getString("email");

        if ("INDIVIDUAL".equals(rs.getString("customer_type"))) {
            return new IndividualCustomer(userId, username, passwordHash, true, customerId,
                    address, phone, email, rs.getString("first_name"), rs.getString("surname"),
                    rs.getString("id_number"), rs.getBoolean("employed"));
        }
        return new CompanyCustomer(userId, username, passwordHash, true, customerId,
                address, phone, email, rs.getString("company_name"),
                rs.getString("registration_number"));
    }

    // ---------------- Update ----------------

    /** Saves changed contact details (address, phone, email) and the employed flag. */
    public boolean update(Customer c) {
        String sql = "UPDATE customers SET address = ?, phone_number = ?, email = ?, employed = ? "
                + "WHERE customer_id = ?";
        try (Connection con = database.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, c.getAddress());
            ps.setString(2, c.getPhoneNumber());
            ps.setString(3, c.getEmail());
            if (c instanceof IndividualCustomer individual) {
                ps.setBoolean(4, individual.isEmployed());
            } else {
                ps.setNull(4, Types.BOOLEAN);
            }
            ps.setString(5, c.getCustomerId());
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new DataAccessException("Could not update customer " + c.getCustomerId(), e);
        }
    }

    // ---------------- Delete ----------------

    /** Deletes the customer together with their accounts, transactions and login. */
    public boolean delete(String customerId) {
        try (Connection con = database.getConnection()) {
            con.setAutoCommit(false);
            try {
                Integer userId = null;
                try (PreparedStatement ps = con.prepareStatement(
                        "SELECT user_id FROM customers WHERE customer_id = ?")) {
                    ps.setString(1, customerId);
                    try (ResultSet rs = ps.executeQuery()) {
                        if (rs.next()) userId = rs.getInt(1);
                    }
                }
                if (userId == null) {
                    con.rollback();
                    return false;
                }

                run(con, "DELETE FROM transactions WHERE account_number IN "
                        + "(SELECT account_number FROM accounts WHERE customer_id = ?)", customerId);
                run(con, "DELETE FROM accounts WHERE customer_id = ?", customerId);
                run(con, "DELETE FROM customers WHERE customer_id = ?", customerId);
                run(con, "DELETE FROM users WHERE user_id = ?", userId);
                con.commit();
                return true;
            } catch (SQLException | RuntimeException e) {
                con.rollback();
                throw e;
            }
        } catch (SQLException e) {
            throw new DataAccessException("Could not delete customer " + customerId, e);
        }
    }

    private static void run(Connection con, String sql, Object param) throws SQLException {
        try (PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setObject(1, param);
            ps.executeUpdate();
        }
    }
}