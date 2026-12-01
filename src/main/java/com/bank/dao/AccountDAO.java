package com.bank.dao;

import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;

import com.bank.model.Account;
import com.bank.model.ChequeAccount;
import com.bank.model.Customer;
import com.bank.model.IndividualCustomer;
import com.bank.model.InvestmentAccount;
import com.bank.model.SavingsAccount;
import com.bank.model.Transaction;
import com.bank.model.TransactionType;

/** Saves, loads, updates and deletes accounts together with their transactions. */
public class AccountDAO {
    private static final String SELECT = """
            SELECT account_number, account_type, branch, date_opened, balance,
                   employer_name, employer_address
            FROM accounts
            """;

    private final Database database;

    public AccountDAO(Database database) {
        this.database = database;
    }

    // ---------------- Create ----------------

    /** Saves a new account and every transaction it already has. The owner must be saved first. */
    public void save(Account account) {
        try (Connection con = database.getConnection()) {
            con.setAutoCommit(false);
            try {
                insertAccount(con, account);
                for (Transaction t : account.getTransactionHistory()) {
                    insertTransaction(con, account.getAccountNumber(), t);
                }
                con.commit();
            } catch (SQLException | RuntimeException e) {
                con.rollback();
                throw e;
            }
        } catch (SQLException e) {
            throw new DataAccessException("Could not save account " + account.getAccountNumber(), e);
        }
    }

    private void insertAccount(Connection con, Account a) throws SQLException {
        String sql = """
                INSERT INTO accounts (account_number, account_type, branch, date_opened, balance,
                    customer_id, employer_name, employer_address)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                """;
        try (PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, a.getAccountNumber());
            ps.setString(2, a.getAccountType());
            ps.setString(3, a.getBranch());
            ps.setDate(4, Date.valueOf(a.getDateOpened()));
            ps.setDouble(5, a.getBalance());
            ps.setString(6, a.getOwner().getCustomerId());
            if (a instanceof ChequeAccount cheque) {
                ps.setString(7, cheque.getEmployerName());
                ps.setString(8, cheque.getEmployerAddress());
            } else {
                ps.setNull(7, Types.VARCHAR);
                ps.setNull(8, Types.VARCHAR);
            }
            ps.executeUpdate();
        }
    }

    private void insertTransaction(Connection con, String accountNumber, Transaction t)
            throws SQLException {
        String sql = """
                INSERT INTO transactions (account_number, transaction_id, transaction_type,
                    amount, date_time, balance_after)
                VALUES (?, ?, ?, ?, ?, ?)
                """;
        try (PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, accountNumber);
            ps.setInt(2, t.getTransactionId());
            ps.setString(3, t.getType().name());
            ps.setDouble(4, t.getAmount());
            ps.setTimestamp(5, Timestamp.valueOf(t.getDateTime()));
            ps.setDouble(6, t.getBalanceAfter());
            ps.executeUpdate();
        }
    }

    // ---------------- Read ----------------

    /**
     * Loads all accounts of this customer and attaches them to the Customer object,
     * so customer.getAccounts() works again. Returns the accounts that were attached.
     */
    public List<Account> loadAccountsOf(Customer owner) {
        List<Account> loaded = new ArrayList<>();
        String sql = SELECT + " WHERE customer_id = ? ORDER BY account_number";
        try (Connection con = database.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, owner.getCustomerId());
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Account account = map(con, rs, owner);
                    if (owner.getAccount(account.getAccountNumber()) == null) {
                        owner.addAccount(account);
                        loaded.add(account);
                    }
                }
            }
        } catch (SQLException e) {
            throw new DataAccessException("Could not load accounts of " + owner.getCustomerId(), e);
        }
        return loaded;
    }

    /** Returns one account of this owner (not attached to the owner), or null if not found. */
    public Account findByNumber(String accountNumber, Customer owner) {
        String sql = SELECT + " WHERE account_number = ? AND customer_id = ?";
        try (Connection con = database.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, accountNumber);
            ps.setString(2, owner.getCustomerId());
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? map(con, rs, owner) : null;
            }
        } catch (SQLException e) {
            throw new DataAccessException("Could not read account " + accountNumber, e);
        }
    }

    /** Turns one database row (plus its transactions) back into the right account class. */
    private Account map(Connection con, ResultSet rs, Customer owner) throws SQLException {
        String type = rs.getString("account_type");
        String number = rs.getString("account_number");
        String branch = rs.getString("branch");

        Account account;
        if ("Savings".equals(type)) {
            account = new SavingsAccount(number, branch, owner);
        } else if ("Investment".equals(type)) {
            // The constructor needs the minimum opening deposit; restore() below
            // replaces that balance and history with the stored ones.
            account = new InvestmentAccount(number, branch, owner,
                    InvestmentAccount.MIN_OPENING_DEPOSIT);
        } else if ("Cheque".equals(type)) {
            if (!(owner instanceof IndividualCustomer individual)) {
                throw new IllegalStateException(
                        "Cheque account " + number + " belongs to a non-individual customer");
            }
            account = new ChequeAccount(number, branch, individual,
                    rs.getString("employer_name"), rs.getString("employer_address"));
        } else {
            throw new IllegalStateException("Unknown account type: " + type);
        }

        account.restore(rs.getDouble("balance"), rs.getDate("date_opened").toLocalDate(),
                loadTransactions(con, number));
        return account;
    }

    private List<Transaction> loadTransactions(Connection con, String accountNumber)
            throws SQLException {
        String sql = """
                SELECT transaction_id, transaction_type, amount, date_time, balance_after
                FROM transactions WHERE account_number = ? ORDER BY transaction_id
                """;
        List<Transaction> result = new ArrayList<>();
        try (PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, accountNumber);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    result.add(new Transaction(
                            rs.getInt("transaction_id"),
                            TransactionType.valueOf(rs.getString("transaction_type")),
                            rs.getDouble("amount"),
                            rs.getTimestamp("date_time").toLocalDateTime(),
                            rs.getDouble("balance_after")));
                }
            }
        }
        return result;
    }

    // ---------------- Update ----------------

    /**
     * Saves the account's current balance and any transactions not stored yet.
     * Call this after every deposit, withdrawal or interest payment.
     */
    public boolean update(Account account) {
        try (Connection con = database.getConnection()) {
            con.setAutoCommit(false);
            try {
                int rows;
                try (PreparedStatement ps = con.prepareStatement(
                        "UPDATE accounts SET balance = ? WHERE account_number = ?")) {
                    ps.setDouble(1, account.getBalance());
                    ps.setString(2, account.getAccountNumber());
                    rows = ps.executeUpdate();
                }
                if (rows == 0) {
                    con.rollback();
                    return false;
                }

                int lastStored;
                try (PreparedStatement ps = con.prepareStatement(
                        "SELECT COALESCE(MAX(transaction_id), 0) FROM transactions "
                                + "WHERE account_number = ?")) {
                    ps.setString(1, account.getAccountNumber());
                    try (ResultSet rs = ps.executeQuery()) {
                        rs.next();
                        lastStored = rs.getInt(1);
                    }
                }

                for (Transaction t : account.getTransactionHistory()) {
                    if (t.getTransactionId() > lastStored) {
                        insertTransaction(con, account.getAccountNumber(), t);
                    }
                }
                con.commit();
                return true;
            } catch (SQLException | RuntimeException e) {
                con.rollback();
                throw e;
            }
        } catch (SQLException e) {
            throw new DataAccessException("Could not update account " + account.getAccountNumber(), e);
        }
    }

    // ---------------- Delete ----------------

    /** Deletes the account and all its transactions. */
    public boolean delete(String accountNumber) {
        try (Connection con = database.getConnection()) {
            con.setAutoCommit(false);
            try {
                try (PreparedStatement ps = con.prepareStatement(
                        "DELETE FROM transactions WHERE account_number = ?")) {
                    ps.setString(1, accountNumber);
                    ps.executeUpdate();
                }
                int rows;
                try (PreparedStatement ps = con.prepareStatement(
                        "DELETE FROM accounts WHERE account_number = ?")) {
                    ps.setString(1, accountNumber);
                    rows = ps.executeUpdate();
                }
                con.commit();
                return rows > 0;
            } catch (SQLException | RuntimeException e) {
                con.rollback();
                throw e;
            }
        } catch (SQLException e) {
            throw new DataAccessException("Could not delete account " + accountNumber, e);
        }
    }
}
