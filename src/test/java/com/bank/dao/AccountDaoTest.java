package com.bank.dao;

import java.time.Duration;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.bank.model.Account;
import com.bank.model.ChequeAccount;
import com.bank.model.CompanyCustomer;
import com.bank.model.Customer;
import com.bank.model.IndividualCustomer;
import com.bank.model.InvestmentAccount;
import com.bank.model.SavingsAccount;
import com.bank.model.Transaction;
import com.bank.model.TransactionType;

class AccountDaoTest {
    private static final double EPS = 0.001;

    private CustomerDAO customers;
    private AccountDAO accounts;
    private IndividualCustomer thabo;
    private CompanyCustomer acme;

    @BeforeEach
    void setUp() {
        Database db = new Database("jdbc:h2:mem:" + UUID.randomUUID() + ";DB_CLOSE_DELAY=-1");
        db.createTables();
        customers = new CustomerDAO(db);
        accounts = new AccountDAO(db);

        thabo = new IndividualCustomer(2, "thabo", "pass123", "C001", "Plot 12, Gaborone",
                "71234567", "thabo@mail.com", "Thabo", "Molefe", "123456789", true);
        acme = new CompanyCustomer(3, "acme", "acme123", "C002", "Plot 5, Gaborone",
                "3900000", "info@acme.co.bw", "Acme Ltd", "BW000123");
        customers.save(thabo);
        customers.save(acme);
    }

    /** Loads a customer and their accounts from the database, as a fresh start would. */
    private List<Account> reloadAccountsOf(String customerId) {
        Customer fresh = customers.findById(customerId);
        return accounts.loadAccountsOf(fresh);
    }

    @Test
    void savingsAccountSurvivesSaveAndLoad() {
        SavingsAccount savings = new SavingsAccount("SAV1", "Main", thabo);
        savings.deposit(1000);
        accounts.save(savings);

        List<Account> loaded = reloadAccountsOf("C001");
        assertEquals(1, loaded.size());
        Account a = loaded.get(0);
        assertTrue(a instanceof SavingsAccount);
        assertEquals("SAV1", a.getAccountNumber());
        assertEquals("Main", a.getBranch());
        assertEquals(1000.00, a.getBalance(), EPS);
        assertEquals(savings.getDateOpened(), a.getDateOpened());

        assertEquals(1, a.getTransactionHistory().size());
        Transaction original = savings.getTransactionHistory().get(0);
        Transaction stored = a.getTransactionHistory().get(0);
        assertEquals(TransactionType.DEPOSIT, stored.getType());
        assertEquals(1000.00, stored.getBalanceAfter(), EPS);
        assertTrue(Duration.between(original.getDateTime(), stored.getDateTime())
                .abs().toMillis() < 1);
    }

    @Test
    void investmentAccountKeepsHistoryAndContinuesNumbering() {
        InvestmentAccount inv = new InvestmentAccount("INV1", "Main", thabo, 1000);
        inv.payInterest();   // +50.00
        accounts.save(inv);

        Account a = reloadAccountsOf("C001").get(0);
        assertTrue(a instanceof InvestmentAccount);
        assertEquals(1050.00, a.getBalance(), EPS);
        assertEquals(2, a.getTransactionHistory().size());
        assertEquals(50.00, a.getInterestEarned(), EPS);

        // a new transaction after loading gets the next number
        assertTrue(a.deposit(10));
        List<Transaction> history = a.getTransactionHistory();
        assertEquals(3, history.get(history.size() - 1).getTransactionId());
    }

    @Test
    void chequeAccountKeepsEmployerDetails() {
        ChequeAccount cheque = new ChequeAccount("CHQ1", "Main", thabo, "Acme Ltd", "Plot 5, Gaborone");
        cheque.deposit(500);
        accounts.save(cheque);

        Account a = reloadAccountsOf("C001").get(0);
        assertTrue(a instanceof ChequeAccount);
        assertEquals("Acme Ltd", ((ChequeAccount) a).getEmployerName());
        assertEquals("Plot 5, Gaborone", ((ChequeAccount) a).getEmployerAddress());
        assertTrue(a.withdraw(200));
        assertEquals(300.00, a.getBalance(), EPS);
    }

    @Test
    void updateStoresNewBalanceAndOnlyNewTransactions() {
        SavingsAccount savings = new SavingsAccount("SAV2", "Main", thabo);
        savings.deposit(500);
        accounts.save(savings);

        savings.deposit(250);
        assertTrue(accounts.update(savings));
        assertTrue(accounts.update(savings));   // calling it twice must not duplicate anything

        Account a = reloadAccountsOf("C001").get(0);
        assertEquals(750.00, a.getBalance(), EPS);
        assertEquals(2, a.getTransactionHistory().size());
    }

    @Test
    void deleteRemovesAccountAndItsTransactions() {
        SavingsAccount savings = new SavingsAccount("SAV3", "Main", thabo);
        savings.deposit(100);
        accounts.save(savings);

        assertTrue(accounts.delete("SAV3"));
        assertTrue(reloadAccountsOf("C001").isEmpty());
        assertFalse(accounts.delete("SAV3"));   // already gone
    }

    @Test
    void deletingACustomerAlsoRemovesTheirAccounts() {
        SavingsAccount savings = new SavingsAccount("SAV4", "Main", thabo);
        savings.deposit(100);
        accounts.save(savings);

        assertTrue(customers.delete("C001"));
        customers.save(new IndividualCustomer(2, "thabo", "pass123", "C001", "Plot 12",
                "71234567", "thabo@mail.com", "Thabo", "Molefe", "123456789", true));
        assertTrue(reloadAccountsOf("C001").isEmpty());
        assertNull(accounts.findByNumber("SAV4", thabo));
    }

    @Test
    void accountForUnsavedCustomerIsRejected() {
        IndividualCustomer stranger = new IndividualCustomer(8, "stranger", "pw", "C008", "Plot 1",
                "1", "s@x.com", "S", "T", "1", true);
        SavingsAccount orphan = new SavingsAccount("SAV9", "Main", stranger);

        assertThrows(DataAccessException.class, () -> accounts.save(orphan));
        assertNull(accounts.findByNumber("SAV9", stranger));
    }

    @Test
    void customersOnlySeeTheirOwnAccounts() {
        accounts.save(new SavingsAccount("SAV5", "Main", thabo));
        accounts.save(new SavingsAccount("SAV6", "Main", acme));

        List<Account> thabos = reloadAccountsOf("C001");
        List<Account> acmes = reloadAccountsOf("C002");
        assertEquals(1, thabos.size());
        assertEquals("SAV5", thabos.get(0).getAccountNumber());
        assertEquals(1, acmes.size());
        assertEquals("SAV6", acmes.get(0).getAccountNumber());
    }
}