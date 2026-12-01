package com.bank;

import static org.junit.jupiter.api.Assertions.*;

import com.bank.dao.BankRepository;
import com.bank.dao.Database;
import com.bank.dao.SampleData;
import com.bank.model.Account;
import com.bank.model.BankAdministrator;
import com.bank.model.ChequeAccount;
import com.bank.model.CompanyCustomer;
import com.bank.model.Customer;
import com.bank.model.IndividualCustomer;
import com.bank.model.InvestmentAccount;
import com.bank.model.Role;
import com.bank.model.Transaction;
import com.bank.model.TransactionType;
import com.bank.model.User;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Integration tests: login -> model rules -> database, including a simulated restart.
 * Each test follows the same steps the controllers perform.
 */
class IntegrationTest {
    private static final double EPS = 0.001;
    private Database db;

    @BeforeEach
    void setUp() {
        db = new Database("jdbc:h2:mem:" + UUID.randomUUID() + ";DB_CLOSE_DELAY=-1");
    }

    /** Does what BankApp does at startup: create tables, seed an empty database, load everything. */
    private BankAdministrator startApp() {
        db.createTables();
        BankRepository repo = new BankRepository(db);
        if (repo.isEmpty()) {
            SampleData.insert(repo);
        }
        return repo.loadBank();
    }

    /** Logs in like LoginController does: the administrator first, then the customers. */
    private static User login(BankAdministrator admin, String username, String password) {
        if (admin.login(username, password)) return admin;
        for (Customer c : admin.getCustomers()) {
            if (c.login(username, password)) return c;
        }
        return null;
    }

    private static Customer customer(BankAdministrator admin, String username) {
        for (Customer c : admin.getCustomers()) {
            if (c.getUsername().equals(username)) return c;
        }
        return null;
    }

    private static Transaction last(Account account) {
        List<Transaction> history = account.getTransactionHistory();
        return history.get(history.size() - 1);
    }

    @Test
    void loginWorksWithPasswordsStoredAsHashes() throws SQLException {
        BankAdministrator admin = startApp();

        assertSame(admin, login(admin, "admin", "admin123"));
        User thabo = login(admin, "thabo", "pass123");
        assertNotNull(thabo);
        assertEquals(Role.CUSTOMER, thabo.getRole());
        assertNull(login(admin, "thabo", "wrong"));
        assertNull(login(admin, "nobody", "pass123"));

        try (Connection c = db.getConnection();
             Statement st = c.createStatement();
             ResultSet rs = st.executeQuery(
                     "SELECT password_hash FROM users WHERE username = 'thabo'")) {
            assertTrue(rs.next());
            assertNotEquals("pass123", rs.getString(1));   // never stored as plain text
            assertEquals(64, rs.getString(1).length());     // SHA-256 hash
        }
    }

    @Test
    void customerDepositIsSavedAndSurvivesRestart() {
        BankAdministrator admin = startApp();
        BankRepository repo = new BankRepository(db);
        Customer thabo = (Customer) login(admin, "thabo", "pass123");
        Account savings = thabo.getAccount("SAV001");           // starts at 2000.00

        assertTrue(savings.deposit(500));                       // core model
        repo.updateAccount(savings);                            // database

        Account reloaded = customer(startApp(), "thabo").getAccount("SAV001");   // "restart"
        assertEquals(2500.00, reloaded.getBalance(), EPS);
        Transaction t = last(reloaded);
        assertEquals(TransactionType.DEPOSIT, t.getType());
        assertEquals(500.00, t.getAmount(), EPS);
        assertEquals(2500.00, t.getBalanceAfter(), EPS);
    }

    @Test
    void validWithdrawalIsSavedAndOverdrawingIsRejected() {
        BankAdministrator admin = startApp();
        BankRepository repo = new BankRepository(db);
        Account cheque = customer(admin, "thabo").getAccount("CHQ001");   // starts at 1500.00

        assertTrue(cheque.withdraw(300));
        repo.updateAccount(cheque);
        assertFalse(cheque.withdraw(5000));   // more than the balance: nothing changes

        Account reloaded = customer(startApp(), "thabo").getAccount("CHQ001");
        assertEquals(1200.00, reloaded.getBalance(), EPS);
        assertEquals(2, reloaded.getTransactionHistory().size());   // deposit + withdrawal
    }

    @Test
    void savingsWithdrawalIsRejectedAndDatabaseIsUnchanged() {
        BankAdministrator admin = startApp();
        Account savings = customer(admin, "thabo").getAccount("SAV001");
        int before = savings.getTransactionHistory().size();

        assertFalse(savings.withdraw(100));

        Account reloaded = customer(startApp(), "thabo").getAccount("SAV001");
        assertEquals(2000.00, reloaded.getBalance(), EPS);
        assertEquals(before, reloaded.getTransactionHistory().size());
    }

    @Test
    void adminRegistersCompanyAndOpensInvestmentAccountWithMinimumDeposit() {
        BankAdministrator admin = startApp();
        BankRepository repo = new BankRepository(db);

        CompanyCustomer company = new CompanyCustomer(12, "baobab", "bao123", "C011",
                "Plot 9, Kasane", "6250000", "info@baobab.co.bw", "Baobab Lodge", "BW001001");
        admin.registerCustomer(company);
        repo.saveCustomer(company);

        assertThrows(IllegalArgumentException.class,
                () -> new InvestmentAccount("INV011", "Main", company, 499.99));

        InvestmentAccount investment = new InvestmentAccount("INV011", "Main", company, 500);
        admin.openAccount(company, investment);
        repo.saveAccount(investment);

        BankAdministrator restarted = startApp();
        assertEquals(11, restarted.getCustomers().size());
        Customer loaded = customer(restarted, "baobab");
        assertTrue(loaded instanceof CompanyCustomer);
        assertEquals(500.00, loaded.getAccount("INV011").getBalance(), EPS);
        assertNotNull(login(restarted, "baobab", "bao123"));   // the new customer can log in
    }

    @Test
    void chequeAccountForUnemployedCustomerIsRejectedAndNothingIsSaved() {
        BankAdministrator admin = startApp();
        IndividualCustomer neo = (IndividualCustomer) customer(admin, "neo");   // not employed

        assertThrows(IllegalArgumentException.class,
                () -> new ChequeAccount("CHQ099", "Main", neo, "Some Shop", "Plot 1"));

        assertNull(customer(startApp(), "neo").getAccount("CHQ099"));
    }

    @Test
    void duplicateCustomerIsRejectedAndDatabaseIsUnchanged() {
        BankAdministrator admin = startApp();
        IndividualCustomer clash = new IndividualCustomer(12, "thabo", "x", "C012", "Plot 1",
                "1", "a@b.com", "A", "B", "1", false);

        assertThrows(IllegalArgumentException.class, () -> admin.registerCustomer(clash));
        assertEquals(10, startApp().getCustomers().size());
    }

    @Test
    void monthlyInterestIsSavedAsInterestTransactions() {
        BankAdministrator admin = startApp();
        BankRepository repo = new BankRepository(db);

        admin.runMonthlyInterest();
        repo.updateAllAccounts(admin.getCustomers());

        Customer thabo = customer(startApp(), "thabo");
        Account investment = thabo.getAccount("INV001");
        assertEquals(1050.00, investment.getBalance(), EPS);       // 1000 + 5%
        Transaction t = last(investment);
        assertEquals(TransactionType.INTEREST, t.getType());
        assertEquals(50.00, t.getAmount(), EPS);
        assertEquals(1050.00, t.getBalanceAfter(), EPS);
        assertEquals(1500.00, thabo.getAccount("CHQ001").getBalance(), EPS);   // cheque: no interest
    }

    @Test
    void startingTheAppTwiceDoesNotDuplicateTheSampleData() {
        assertEquals(10, startApp().getCustomers().size());
        assertEquals(10, startApp().getCustomers().size());
    }

    @Test
    void everyAccountBalanceMatchesItsLastTransaction() throws SQLException {
        BankAdministrator admin = startApp();
        BankRepository repo = new BankRepository(db);

        customer(admin, "thabo").getAccount("SAV001").deposit(123.45);
        customer(admin, "lesego").getAccount("CHQ002").withdraw(250.75);
        admin.runMonthlyInterest();
        repo.updateAllAccounts(admin.getCustomers());

        String sql = """
                SELECT COUNT(*) FROM accounts a
                JOIN transactions t ON t.account_number = a.account_number
                WHERE t.transaction_id =
                      (SELECT MAX(transaction_id) FROM transactions
                       WHERE account_number = a.account_number)
                  AND a.balance <> t.balance_after
                """;
        try (Connection c = db.getConnection();
             Statement st = c.createStatement();
             ResultSet rs = st.executeQuery(sql)) {
            assertTrue(rs.next());
            assertEquals(0, rs.getInt(1));   // no account disagrees with its own history
        }
    }
}
