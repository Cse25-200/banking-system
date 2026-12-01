package com.bank.dao;

import static org.junit.jupiter.api.Assertions.*;

import com.bank.model.Account;
import com.bank.model.BankAdministrator;
import com.bank.model.Customer;
import com.bank.model.IndividualCustomer;
import com.bank.model.SavingsAccount;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class BankRepositoryTest {
    private static final double EPS = 0.001;
    private Database db;

    @BeforeEach
    void setUp() {
        db = new Database("jdbc:h2:mem:" + UUID.randomUUID() + ";DB_CLOSE_DELAY=-1");
        db.createTables();
        SampleData.insert(new BankRepository(db));
    }

    /** Loads the bank from the database, like a fresh start of the application. */
    private BankAdministrator load() {
        return new BankRepository(db).loadBank();
    }

    private static Customer find(BankAdministrator admin, String customerId) {
        for (Customer c : admin.getCustomers()) {
            if (c.getCustomerId().equals(customerId)) return c;
        }
        return null;
    }

    private static Account account(Customer customer, String number) {
        return customer.getAccount(number);
    }

    @Test
    void sampleDataHasTenCustomersAndEveryoneHasAnAccount() {
        BankAdministrator admin = load();
        assertEquals(10, admin.getCustomers().size());
        for (Customer c : admin.getCustomers()) {
            assertFalse(c.getAccounts().isEmpty(), c.getCustomerId() + " has no accounts");
        }
        assertEquals(3, find(admin, "C001").getAccounts().size());
        assertEquals(2000.00, account(find(admin, "C001"), "SAV001").getBalance(), EPS);
        assertTrue(admin.login("admin", "admin123"));
    }

    @Test
    void depositIsStillThereAfterReload() {
        BankRepository repo = new BankRepository(db);
        BankAdministrator admin = repo.loadBank();
        Account savings = account(find(admin, "C001"), "SAV001");
        int before = savings.getTransactionHistory().size();

        assertTrue(savings.deposit(500));
        repo.updateAccount(savings);

        Account reloaded = account(find(load(), "C001"), "SAV001");
        assertEquals(2500.00, reloaded.getBalance(), EPS);
        assertEquals(before + 1, reloaded.getTransactionHistory().size());
    }

    @Test
    void monthlyInterestIsSaved() {
        BankRepository repo = new BankRepository(db);
        BankAdministrator admin = repo.loadBank();
        admin.runMonthlyInterest();
        repo.updateAllAccounts(admin.getCustomers());

        Customer thabo = find(load(), "C001");
        assertEquals(2001.00, account(thabo, "SAV001").getBalance(), EPS);   // +0.05%
        assertEquals(1050.00, account(thabo, "INV001").getBalance(), EPS);   // +5%
        assertEquals(1500.00, account(thabo, "CHQ001").getBalance(), EPS);   // no interest
        assertEquals(1.00, account(thabo, "SAV001").getInterestEarned(), EPS);
    }

    @Test
    void newCustomerAndAccountSurviveReload() {
        BankRepository repo = new BankRepository(db);
        BankAdministrator admin = repo.loadBank();

        IndividualCustomer palesa = new IndividualCustomer(12, "palesa", "pw1234", "C011",
                "Plot 3, Kasane", "78901234", "palesa@mail.com",
                "Palesa", "Modise", "852963741", false);
        admin.registerCustomer(palesa);
        repo.saveCustomer(palesa);
        SavingsAccount savings = new SavingsAccount("SAV011", "Main", palesa);
        admin.openAccount(palesa, savings);
        savings.deposit(300);
        repo.saveAccount(savings);

        BankAdministrator reloaded = load();
        assertEquals(11, reloaded.getCustomers().size());
        Customer loaded = find(reloaded, "C011");
        assertTrue(loaded.login("palesa", "pw1234"));
        assertEquals(300.00, account(loaded, "SAV011").getBalance(), EPS);
    }
}