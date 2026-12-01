package com.bank.dao;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;

/** Opens connections to the H2 database and creates the tables. */
public class Database {
    /** File database stored in the "data" folder of the project. */
    public static final String DEFAULT_URL = "jdbc:h2:./data/bankdb";

    private static final String[] SCHEMA = {
        """
        CREATE TABLE IF NOT EXISTS users (
            user_id        INT PRIMARY KEY,
            username       VARCHAR(50)  NOT NULL UNIQUE,
            password_hash  VARCHAR(64)  NOT NULL,
            user_role      VARCHAR(20)  NOT NULL
        )
        """,
        """
        CREATE TABLE IF NOT EXISTS administrators (
            user_id   INT PRIMARY KEY,
            staff_id  VARCHAR(20) NOT NULL UNIQUE,
            FOREIGN KEY (user_id) REFERENCES users(user_id)
        )
        """,
        """
        CREATE TABLE IF NOT EXISTS customers (
            customer_id          VARCHAR(20)  PRIMARY KEY,
            user_id              INT          NOT NULL UNIQUE,
            customer_type        VARCHAR(20)  NOT NULL,
            address              VARCHAR(200) NOT NULL,
            phone_number         VARCHAR(30)  NOT NULL,
            email                VARCHAR(100) NOT NULL,
            first_name           VARCHAR(50),
            surname              VARCHAR(50),
            id_number            VARCHAR(30),
            employed             BOOLEAN,
            company_name         VARCHAR(100),
            registration_number  VARCHAR(50),
            FOREIGN KEY (user_id) REFERENCES users(user_id)
        )
        """,
        """
        CREATE TABLE IF NOT EXISTS accounts (
            account_number    VARCHAR(20)   PRIMARY KEY,
            account_type      VARCHAR(20)   NOT NULL,
            branch            VARCHAR(50)   NOT NULL,
            date_opened       DATE          NOT NULL,
            balance           DECIMAL(15,2) NOT NULL CHECK (balance >= 0),
            customer_id       VARCHAR(20)   NOT NULL,
            employer_name     VARCHAR(100),
            employer_address  VARCHAR(200),
            FOREIGN KEY (customer_id) REFERENCES customers(customer_id)
        )
        """,
        """
        CREATE TABLE IF NOT EXISTS transactions (
            account_number    VARCHAR(20)   NOT NULL,
            transaction_id    INT           NOT NULL,
            transaction_type  VARCHAR(20)   NOT NULL,
            amount            DECIMAL(15,2) NOT NULL,
            date_time         TIMESTAMP     NOT NULL,
            balance_after     DECIMAL(15,2) NOT NULL,
            PRIMARY KEY (account_number, transaction_id),
            FOREIGN KEY (account_number) REFERENCES accounts(account_number)
        )
        """
    };

    private final String url;

    public Database() {
        this(DEFAULT_URL);
    }

    /** A different URL lets tests use a throw-away in-memory database. */
    public Database(String url) {
        this.url = url;
    }

    public Connection getConnection() throws SQLException {
        return DriverManager.getConnection(url, "sa", "");
    }

    /** Creates the tables if they do not exist yet (safe to call every time the app starts). */
    public void createTables() {
        try (Connection connection = getConnection();
             Statement statement = connection.createStatement()) {
            for (String sql : SCHEMA) {
                statement.execute(sql);
            }
        } catch (SQLException e) {
            throw new DataAccessException("Could not create the database tables", e);
        }
    }
}